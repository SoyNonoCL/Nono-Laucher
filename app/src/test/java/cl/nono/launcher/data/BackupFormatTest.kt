package cl.nono.launcher.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class BackupFormatTest {
    @Test fun idaYVueltaConservaTipos() {
        val original = mapOf<String, Any>(
            "grid_cols" to 6, "weather" to false, "last" to 1733150000000L, "scale" to 1.5f,
            "icon_pack" to "com.linex", "hidden_apps" to setOf("a/b", "c/d#10"),
            "pages" to "[[\"com.whatsapp/x\",\"\"]]",
        )
        val back = BackupManager.decode(BackupManager.encode(original))
        assertEquals(original, back)
    }

    @Test fun omiteLoLocal() {
        val enc = BackupManager.encode(mapOf("widgets" to "[...]", "pages" to "[]"), skip = setOf("widgets"))
        assertFalse(enc.has("widgets"))
    }
}
