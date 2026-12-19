package com.hereliesaz.smartfolders.web

import java.util.concurrent.Executors
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class SnapshotResourceTest {
    @Test fun cancellationFromAnotherThreadDestroysOnceOnOwnerThread() {
        Executors.newSingleThreadExecutor().asCoroutineDispatcher().use { owner ->
            runBlocking {
                withTimeout(5_000) {
                    val started = CompletableDeferred<Thread>()
                    val destructions = mutableListOf<Thread>()
                    val job = launch {
                        withSnapshotResource(
                            dispatcher = owner,
                            create = { Thread.currentThread() },
                            destroy = { thread ->
                                assertSame(thread, Thread.currentThread())
                                destructions.add(Thread.currentThread())
                            },
                        ) { thread ->
                            assertSame(thread, Thread.currentThread())
                            started.complete(thread)
                            awaitCancellation()
                        }
                    }
                    val ownerThread = started.await()
                    assertNotSame(ownerThread, Thread.currentThread())
                    job.cancelAndJoin()
                    assertTrue(job.isCancelled)
                    assertEquals(listOf(ownerThread), destructions)
                }
            }
        }
    }

    @Test fun successAndFailureBothDestroyExactlyOnceOnOwnerThread() {
        Executors.newSingleThreadExecutor().asCoroutineDispatcher().use { owner ->
            runBlocking {
                val destroyed = mutableListOf<Thread>()
                val callingThread = Thread.currentThread()
                val success = withSnapshotResource(
                    dispatcher = owner,
                    create = { Thread.currentThread() },
                    destroy = { thread ->
                        assertSame(thread, Thread.currentThread())
                        destroyed.add(thread)
                    },
                ) { thread ->
                    assertNotSame(callingThread, thread)
                    assertSame(thread, Thread.currentThread())
                    "snapshot"
                }
                assertEquals("snapshot", success)
                assertEquals(1, destroyed.size)
                val failure = IllegalStateException("render failed")
                val actual = runCatching {
                    withSnapshotResource(
                        dispatcher = owner,
                        create = { Thread.currentThread() },
                        destroy = { thread ->
                            assertSame(thread, Thread.currentThread())
                            destroyed.add(thread)
                        },
                    ) { throw failure }
                }.exceptionOrNull()
                // kotlinx.coroutines stack-trace recovery may hand back a copy of the exception when it
                // crosses the dispatcher, so compare what propagated, not the instance.
                assertTrue(actual is IllegalStateException)
                assertEquals(failure.message, actual?.message)
                assertEquals(2, destroyed.size)
                assertSame(destroyed[0], destroyed[1])
            }
        }
    }
}
