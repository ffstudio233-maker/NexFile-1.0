package com.example

import com.example.models.FileCategory
import com.example.utils.FileUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class NexFileOUnitTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun sanitizeFileName_blocksTraversalAndControlChars() {
        assertEquals("secret.txt", FileUtils.sanitizeFileName("../../secret.txt"))
        assertEquals("evil.apk", FileUtils.sanitizeFileName("..\\..\\evil.apk"))
        assertFalse(FileUtils.sanitizeFileName("../..").contains(".."))
        assertEquals("my_file.txt", FileUtils.sanitizeFileName("my:file.txt"))
    }

    @Test
    fun isConfinedTo_enforcesDirectoryBoundary() {
        val base = tempFolder.newFolder("workspace")
        val inside = File(base, "sub/file.txt")
        val sibling = File(base.parentFile, "workspace_evil/file.txt")
        val traversal = File(base, "../outside.txt")
        assertTrue(FileUtils.isConfinedTo(base, inside))
        assertFalse(FileUtils.isConfinedTo(base, sibling))
        assertFalse(FileUtils.isConfinedTo(base, traversal))
    }

    @Test
    fun detectCategory_mapsExtensionsAccurately() {
        assertEquals(FileCategory.IMAGES, FileUtils.detectCategory("photo.jpg", false))
        assertEquals(FileCategory.VIDEOS, FileUtils.detectCategory("clip.mp4", false))
        assertEquals(FileCategory.AUDIO, FileUtils.detectCategory("song.flac", false))
        assertEquals(FileCategory.DOCUMENTS, FileUtils.detectCategory("report.pdf", false))
        assertEquals(FileCategory.ARCHIVES, FileUtils.detectCategory("backup.zip", false))
        assertEquals(FileCategory.CODE, FileUtils.detectCategory("Main.kt", false))
        assertEquals(FileCategory.FOLDERS, FileUtils.detectCategory("anything", true))
    }

    @Test
    fun computeSha256_producesStableDigest() {
        val f = tempFolder.newFile("sample.txt")
        f.writeText("nexfileo")
        val h1 = FileUtils.computeSha256(f)
        val h2 = FileUtils.computeSha256(f)
        assertEquals(h1, h2)
        assertEquals(64, h1?.length)
    }

    @Test
    fun formatBytes_formatsUnitsCleanly() {
        assertEquals("512 B", FileUtils.formatBytes(512))
        assertEquals("1 KB", FileUtils.formatBytes(1024))
        assertEquals("2.5 MB", FileUtils.formatBytes((2.5 * 1024 * 1024).toLong()))
    }
}
