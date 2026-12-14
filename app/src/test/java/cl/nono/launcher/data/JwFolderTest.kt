package cl.nono.launcher.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class JwFolderTest {
    @Test fun matches() {
        assertTrue(JwFolder.isOfficial("org.jw.jwlibrary.mobile"))
        assertTrue(JwFolder.isOfficial("org.jw.jwlanguage"))
        assertFalse(JwFolder.isOfficial("com.whatsapp"))
        assertTrue(JwFolder.isStudy("Biblia"))
        assertTrue(JwFolder.isStudy("Aletheia Interlineal"))
        assertTrue(JwFolder.isStudy("Broadcasting Player"))
        assertTrue(JwFolder.isStudy("Privilegios"))
        assertFalse(JwFolder.isStudy("Netflix"))
    }

    @Test fun sites() {
        assertEquals(6, JwFolder.sites.size)
        assertTrue(JwFolder.sites.all { it.url.startsWith("https://") && it.url.contains("jw.org") })
    }
}
