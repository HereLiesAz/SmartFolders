# Lessons

- A claim in the README is a test case. Restore was advertised with no UI, a Java toolchain was claimed and never configured: grep for the caller before writing "supports".
- A limit enforced on the wrong object passes its own test. `Nesting.add` checked the new leaf, so MAX_DEPTH never bit; test the deep parent, not the deep child.
- Read-then-wait deadlocks the timeout. Drain a process's output on its own thread whenever a timeout must hold.
- Replace files by moving a finished temp over the target; never delete first.
- Anything the UI can reach needs a state that survives recreation, or the flow silently drops.
- Central release workflows inject versionCode/versionName; honour them or the sequence forks.
- Match the platform's muscle memory before inventing a flow. Launcher folders end in a "+" tile and pick from icons; a text checkbox list behind a toolbar button reads as broken, however correct.
