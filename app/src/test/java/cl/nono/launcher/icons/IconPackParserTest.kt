package cl.nono.launcher.icons

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class IconPackParserTest {

    @Test fun normalizaComponentes() {
        assertEquals("com.whatsapp/com.whatsapp.Main", IconPackManager.normalizeComponent("ComponentInfo{com.whatsapp/com.whatsapp.Main}"))
        assertEquals("com.whatsapp/com.whatsapp.Main", IconPackManager.normalizeComponent("ComponentInfo{com.whatsapp/.Main}"))
        assertEquals("a.b/a.b.C", IconPackManager.normalizeComponent(" a.b/a.b.C "))
        assertNull(IconPackManager.normalizeComponent("ComponentInfo{:LAUNCHER_ACTION_APP_DRAWER}"))
    }
}
