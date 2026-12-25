package com.nishan.shubhampowerconnect

import kotlinx.serialization.Serializable
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class UploadValidationTest {
    private val jpeg = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte())
    private val png = byteArrayOf(
        0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A,
    )
    private val gif = "GIF89a".encodeToByteArray()
    private val webp = "RIFF1234WEBP".encodeToByteArray()

    @Test
    fun acceptsKnownImageSignatures() {
        assertEquals(UploadImageType.JPEG, validateImageUpload(jpeg))
        assertEquals(UploadImageType.PNG, validateImageUpload(png))
        assertEquals(UploadImageType.GIF, validateImageUpload(gif))
        assertEquals(UploadImageType.WEBP, validateImageUpload(webp))
    }

    @Test
    fun rejectsOtherFilesAndOversizeImages() {
        assertFailsWith<IllegalArgumentException> {
            validateImageUpload("hello world".encodeToByteArray())
        }
        assertFailsWith<IllegalArgumentException> {
            validateImageUpload(ByteArray(0))
        }
        assertFailsWith<IllegalArgumentException> {
            validateImageUpload(jpeg, maxBytes = 3)
        }
    }

    @Test
    fun checksSpreadsheetSizeAndType() {
        validateSpreadsheetUpload("PK\u0003\u0004sheet".encodeToByteArray())
        assertFailsWith<IllegalArgumentException> {
            validateSpreadsheetUpload("not a sheet".encodeToByteArray())
        }
        assertFailsWith<IllegalArgumentException> {
            validateSpreadsheetUpload("PK\u0003\u0004sheet".encodeToByteArray(), maxBytes = 4)
        }
    }
}

private class MemoryDraftStorage : DraftStorage {
    private val values = mutableMapOf<String, String>()
    override fun read(key: String): String? = values[key]
    override fun write(key: String, value: String) {
        values[key] = value
    }
    override fun remove(key: String) {
        values.remove(key)
    }
}

@Serializable
private data class TestDraft(val name: String = "", val count: Int = 0)

class DraftStoreTest {
    @Test
    fun savesLoadsAndClearsDrafts() {
        val storage = MemoryDraftStorage()
        DraftStore.save(storage, "form", TestDraft(name = "pen", count = 2))
        assertEquals(TestDraft("pen", 2), DraftStore.load<TestDraft>(storage, "form"))
        DraftStore.clear(storage, "form")
        assertNull(DraftStore.load<TestDraft>(storage, "form"))
    }

    @Test
    fun ignoresBadJsonAndBlankTextDrafts() {
        val storage = MemoryDraftStorage()
        storage.write("bad", "{broken")
        assertNull(DraftStore.load<TestDraft>(storage, "bad"))
        DraftStore.saveText(storage, "note", "half typed")
        assertEquals("half typed", DraftStore.loadText(storage, "note"))
        DraftStore.saveText(storage, "note", "   ")
        assertNull(DraftStore.loadText(storage, "note"))
    }
}
