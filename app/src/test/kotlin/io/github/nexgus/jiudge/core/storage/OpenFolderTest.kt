package io.github.nexgus.jiudge.core.storage

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

class OpenFolderTest {
    @Test
    fun `the document id is the path inside the shared storage`() {
        val storage = File("/storage/emulated/0")
        val exports = JiudgeDirs.exportsIn(File(storage, "Documents/Jiudge"))
        assertEquals("primary:Documents/Jiudge/exports", primaryDocumentId(storage, exports))
    }
}
