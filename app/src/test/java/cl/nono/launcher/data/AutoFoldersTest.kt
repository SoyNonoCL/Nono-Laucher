package cl.nono.launcher.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AutoFoldersTest {
    @Test fun marcas() {
        assertEquals("Google", AutoFolders.brandOf("com.google.android.gm"))
        assertEquals("Google", AutoFolders.brandOf("com.android.chrome"))
        assertEquals("Google", AutoFolders.brandOf("com.android.vending"))
        assertEquals("Microsoft", AutoFolders.brandOf("com.microsoft.emmx"))
        assertEquals("Microsoft", AutoFolders.brandOf("com.touchtype.swiftkey"))
        assertEquals("Motorola", AutoFolders.brandOf("com.motorola.securityhub"))
        assertEquals("Meta", AutoFolders.brandOf("com.whatsapp"))
        assertEquals("Meta", AutoFolders.brandOf("com.whatsapp.w4b"))
        assertEquals("Meta", AutoFolders.brandOf("com.instagram.barcelona"))
        assertNull(AutoFolders.brandOf("com.brave.browser"))
        assertNull(AutoFolders.brandOf("cl.bancoestado.app"))
    }

    @Test fun claves() {
        assertEquals("shortcut:com.android.chrome|abc|0", Keys.shortcutKey("com.android.chrome", "abc", 0))
        assertEquals(true, Keys.isApp("shortcut:x|y|0"))
        assertEquals(true, Keys.isAutoFolder("auto:google"))
    }
}
