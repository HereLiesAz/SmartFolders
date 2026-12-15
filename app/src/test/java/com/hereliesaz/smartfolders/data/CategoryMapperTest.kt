package com.hereliesaz.smartfolders.data

import android.content.pm.ApplicationInfo
import com.hereliesaz.smartfolders.core.AppCategory
import org.junit.Assert.assertEquals
import org.junit.Test

class CategoryMapperTest {
    @Test fun mapsKnownAndFallsBack() {
        assertEquals(AppCategory.GAME, CategoryMapper.map(ApplicationInfo.CATEGORY_GAME))
        assertEquals(AppCategory.MAPS, CategoryMapper.map(ApplicationInfo.CATEGORY_MAPS))
        assertEquals(AppCategory.OTHER, CategoryMapper.map(ApplicationInfo.CATEGORY_UNDEFINED))
        assertEquals(AppCategory.OTHER, CategoryMapper.map(-1))
    }
}
