package com.example.mh4ueditor

import javax.crypto.Cipher
import javax.crypto.spec.SecretKeySpec
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.charset.Charset

/** Implements the save transformation used by mh4edit 1.0.2 (81408-byte user1). */
class Mh4uSave private constructor(
    private val plain: ByteArray,
    val saveKey: Int
) {
    data class Profile(val name: String, val hunterRank: Long, val hunterRankPoints: Long, val funds: Long)
    data class ItemSlot(val slot: Int, val id: Int, val count: Int, val name: String)

    fun profile(): Profile {
        val b = ByteBuffer.wrap(plain).order(ByteOrder.LITTLE_ENDIAN)
        val nameBytes = plain.copyOfRange(8, 32)
        val name = String(nameBytes, Charset.forName("UTF-16LE")).trimEnd('\u0000')
        val base = 8
        return Profile(
            name = name,
            hunterRank = b.getInt(base + 44).toLong() and 0xffffffffL,
            hunterRankPoints = b.getInt(base + 48).toLong() and 0xffffffffL,
            funds = b.getInt(base + 52).toLong() and 0xffffffffL
        )
    }

    fun itemAt(slot: Int, names: List<String>): ItemSlot {
        require(slot in 0 until ITEM_COUNT)
        val offset = ITEM_OFFSET + slot * 4
        val id = u16(plain, offset) and 0x7ff
        val count = u16(plain, offset + 2)
        return ItemSlot(slot, id, count, names.getOrNull(id) ?: "<UNDEF>")
    }

    fun updateItem(slot: Int, id: Int, count: Int) {
        require(slot in 0 until ITEM_COUNT)
        require(id in 0..0x7ff)
        require(count in 0..99)
        val offset = ITEM_OFFSET + slot * 4
        // Bit 11-15 dibaca sebagai bukan bagian ID (lihat itemAt); pertahankan agar tidak merusak data asli.
        val preservedHighBits = u16(plain, offset) and 0x7ff.inv() and 0xffff
        putU16(plain, offset, preservedHighBits or id)
        putU16(plain, offset + 2, count)
    }

    fun nonEmptyItems(names: List<String>): List<ItemSlot> =
        (0 until ITEM_COUNT).map { itemAt(it, names) }.filter { it.count > 0 || it.id > 0 }

    /**
     * Enkripsi lalu dekripsi ulang hasilnya dan bandingkan dengan data saat ini.
     * Melempar exception jika hasil tidak identik, sehingga file rusak tidak pernah ditulis.
     */
    fun encryptVerified(): ByteArray {
        val out = encrypt()
        check(out.size == SAVE_SIZE) { "Ukuran hasil enkripsi salah (${out.size} byte)." }
        val reopened = decrypt(out)
        check(reopened.saveKey == saveKey) { "Save key hasil enkripsi tidak cocok." }
        check(reopened.plainBytes().contentEquals(finalizedPlain())) {
            "Verifikasi ulang gagal: data hasil dekripsi berbeda dari data yang diedit."
        }
        return out
    }

    /** Salinan data plaintext (untuk perbandingan/tes). */
    fun plainBytes(): ByteArray = plain.copyOf()

    /**
     * Referensi LANGSUNG ke buffer plaintext (header 8 byte + data). Perubahan pada array ini langsung menjadi isi save;
     * dipakai oleh lapisan edit Java (paket core) yang melakukan validasi sebelum menulis.
     */
    fun buffer(): ByteArray = plain

    /** Plaintext dengan header dan checksum yang sudah dihitung ulang, sama seperti yang ditulis encrypt(). */
    private fun finalizedPlain(): ByteArray {
        val out = plain.copyOf()
        var checksum = 0L
        for (i in 8 until out.size) checksum = (checksum + (out[i].toInt() and 0xff)) and 0xffffffffL
        putU16(out, 0, 16)
        putU16(out, 2, saveKey)
        ByteBuffer.wrap(out).order(ByteOrder.LITTLE_ENDIAN).putInt(4, checksum.toInt())
        return out
    }

    /** Encrypts to a new byte array; the loaded source file is never overwritten. */
    fun encrypt(): ByteArray {
        val out = plain.copyOf()
        var checksum = 0L
        for (i in 8 until out.size) checksum = (checksum + (out[i].toInt() and 0xff)) and 0xffffffffL
        putU16(out, 0, 16)
        putU16(out, 2, saveKey)
        ByteBuffer.wrap(out).order(ByteOrder.LITTLE_ENDIAN).putInt(4, checksum.toInt())
        xorSaveKey(out, saveKey)
        reverseWords(out)
        blowfish(out, Cipher.ENCRYPT_MODE)
        reverseWords(out)
        return out
    }

    companion object {
        const val SAVE_SIZE = 81408
        const val ITEM_COUNT = 1400
        private const val ITEM_OFFSET = 8 + 0x15e
        private val KEY = "blowfish key iorajegqmrna4itjeangmb agmwgtobjteowhv9mope".toByteArray(Charsets.US_ASCII)

        @JvmStatic
        fun decrypt(encrypted: ByteArray): Mh4uSave {
            require(encrypted.size == SAVE_SIZE) { "Ukuran user1 harus $SAVE_SIZE byte; file ini ${encrypted.size} byte." }
            val data = encrypted.copyOf()
            reverseWords(data)
            blowfish(data, Cipher.DECRYPT_MODE)
            reverseWords(data)
            val magic = u16(data, 0)
            require(magic == 16) { "Header save tidak cocok (magic=$magic). Pastikan yang dipilih adalah file user1 MH4U terenkripsi." }
            val key = u16(data, 2)
            xorSaveKey(data, key)
            val stored = ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN).getInt(4).toLong() and 0xffffffffL
            var calculated = 0L
            for (i in 8 until data.size) calculated = (calculated + (data[i].toInt() and 0xff)) and 0xffffffffL
            require(stored == calculated) { "Checksum tidak cocok. File mungkin rusak atau bukan save MH4U yang didukung." }
            return Mh4uSave(data, key)
        }

        /** Bangun dari plaintext yang sudah didekripsi (memulihkan sesi edit, dan tes). Data disalin. */
        @JvmStatic
        fun fromPlain(plain: ByteArray, key: Int): Mh4uSave {
            require(plain.size == SAVE_SIZE) { "Ukuran data harus $SAVE_SIZE byte." }
            require(key in 0..0xffff) { "Save key di luar rentang." }
            return Mh4uSave(plain.copyOf(), key)
        }

        private fun blowfish(data: ByteArray, mode: Int) {
            val cipher = Cipher.getInstance("Blowfish/ECB/NoPadding")
            cipher.init(mode, SecretKeySpec(KEY, "Blowfish"))
            val result = cipher.doFinal(data)
            System.arraycopy(result, 0, data, 0, data.size)
        }

        private fun reverseWords(data: ByteArray) {
            var i = 0
            while (i < data.size) {
                var t = data[i]; data[i] = data[i + 3]; data[i + 3] = t
                t = data[i + 1]; data[i + 1] = data[i + 2]; data[i + 2] = t
                i += 4
            }
        }

        private fun xorSaveKey(data: ByteArray, originalKey: Int) {
            var key = originalKey
            var i = 4
            while (i < data.size) {
                if (key == 0) key = 1
                key = (key * 0xb0) % 0xff53
                val value = ((data[i].toInt() and 0xff) or ((data[i + 1].toInt() and 0xff) shl 8)) xor key
                data[i] = value.toByte()
                data[i + 1] = (value ushr 8).toByte()
                i += 2
            }
        }

        private fun u16(data: ByteArray, offset: Int): Int =
            (data[offset].toInt() and 0xff) or ((data[offset + 1].toInt() and 0xff) shl 8)

        private fun putU16(data: ByteArray, offset: Int, value: Int) {
            data[offset] = value.toByte()
            data[offset + 1] = (value ushr 8).toByte()
        }
    }
}
