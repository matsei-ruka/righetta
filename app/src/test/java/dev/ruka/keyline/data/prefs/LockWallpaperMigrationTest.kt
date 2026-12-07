package dev.ruka.keyline.data.prefs

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LockWallpaperMigrationTest {
    @Test
    fun absentFlagMigratesAndACompletedMigrationDoesNot() {
        assertTrue(lockWallpaperNeedsMigration(null))
        assertTrue(lockWallpaperNeedsMigration(false))
        assertFalse(lockWallpaperNeedsMigration(true))
    }
}
