package cl.nono.launcher.data

import cl.nono.launcher.badges.BadgeFilter
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BadgeFilterTest {
    @Test fun defaults() {
        assertTrue(BadgeFilter.allowedByDefault("com.whatsapp", AppCategories.COMMUNICATION))
        assertTrue(BadgeFilter.allowedByDefault("com.google.android.calendar", AppCategories.PRODUCTIVITY))
        assertTrue(BadgeFilter.allowedByDefault("com.microsoft.teams", AppCategories.PRODUCTIVITY))
        assertFalse(BadgeFilter.allowedByDefault("com.netflix.mediaclient", AppCategories.VIDEO))
        assertFalse(BadgeFilter.allowedByDefault("com.spotify.music", AppCategories.MUSIC))
    }

    @Test fun manualWins() {
        assertTrue(BadgeFilter.allowed("com.spotify.music", AppCategories.MUSIC, setOf("com.spotify.music"), emptySet()))
        assertFalse(BadgeFilter.allowed("com.whatsapp", AppCategories.COMMUNICATION, emptySet(), setOf("com.whatsapp")))
    }
}
