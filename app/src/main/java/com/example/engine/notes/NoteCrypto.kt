package com.example.engine.notes

import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

class NotePasswordRequiredException(
    message: String = "Este archivo está cifrado. Introduce la contraseña para abrirlo."
) : SecurityException(message)

/**
 * Cifrado AES-256-GCM con derivación PBKDF2WithHmacSHA256 para paquetes `.nxn` y `.nxbackup`.
 * Formato binario: "NXNC1" (5 bytes) + salt (16 bytes) + IV (12 bytes) + ciphertext GCM.
 */
object NexoNotesCrypto {
    private val MAGIC = byteArrayOf('N'.code.toByte(), 'X'.code.toByte(), 'N'.code.toByte(), 'C'.code.toByte(), '1'.code.toByte())
    private const val SALT_LEN = 16
    private const val IV_LEN = 12
    private const val ITERATIONS = 100_000
    private const val KEY_BITS = 256
    private const val GCM_TAG_BITS = 128

    fun isEncryptedPayload(bytes: ByteArray): Boolean {
        if (bytes.size <= MAGIC.size + SALT_LEN + IV_LEN) return false
        for (i in MAGIC.indices) {
            if (bytes[i] != MAGIC[i]) return false
        }
        return true
    }

    fun encrypt(plainBytes: ByteArray, password: String): ByteArray {
        require(password.isNotEmpty()) { "La contraseña no puede estar vacía." }
        val rng = SecureRandom()
        val salt = ByteArray(SALT_LEN).also { rng.nextBytes(it) }
        val iv = ByteArray(IV_LEN).also { rng.nextBytes(it) }
        val key = deriveKey(password, salt)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        val encrypted = cipher.doFinal(plainBytes)

        return ByteArray(MAGIC.size + SALT_LEN + IV_LEN + encrypted.size).apply {
            var pos = 0
            MAGIC.copyInto(this, pos); pos += MAGIC.size
            salt.copyInto(this, pos); pos += SALT_LEN
            iv.copyInto(this, pos); pos += IV_LEN
            encrypted.copyInto(this, pos)
        }
    }

    fun decrypt(payload: ByteArray, password: String?): ByteArray {
        if (!isEncryptedPayload(payload)) return payload
        if (password.isNullOrEmpty()) {
            throw NotePasswordRequiredException()
        }
        val minSize = MAGIC.size + SALT_LEN + IV_LEN + 16
        if (payload.size < minSize) {
            throw SecurityException("Archivo cifrado corrupto o incompleto.")
        }
        val saltStart = MAGIC.size
        val ivStart = saltStart + SALT_LEN
        val dataStart = ivStart + IV_LEN

        val salt = payload.copyOfRange(saltStart, ivStart)
        val iv = payload.copyOfRange(ivStart, dataStart)
        val cipherBytes = payload.copyOfRange(dataStart, payload.size)

        val key = deriveKey(password, salt)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        return try {
            cipher.doFinal(cipherBytes)
        } catch (ex: Throwable) {
            throw SecurityException("Contraseña incorrecta o archivo cifrado dañado.", ex)
        }
    }

    /**
     * Valida que una entrada ZIP no intente escapar del directorio permitido (path traversal).
     */
    fun validateSafeZipEntryName(entryName: String, allowedSingleFiles: Set<String>, allowedDirPrefix: String): String {
        val normalized = entryName.replace('\\', '/')
        if (normalized.isEmpty() ||
            normalized.startsWith("/") ||
            normalized.contains("..") ||
            normalized.contains(":") ||
            normalized.contains('\u0000')
        ) {
            throw SecurityException("Entrada ZIP no segura: $entryName")
        }
        if (normalized in allowedSingleFiles) return normalized
        if (normalized.startsWith(allowedDirPrefix) && normalized.length > allowedDirPrefix.length) {
            val remainder = normalized.removePrefix(allowedDirPrefix)
            if (remainder.isNotEmpty() && !remainder.startsWith("/")) {
                return normalized
            }
        }
        throw SecurityException("Entrada ZIP fuera de ruta permitida: $entryName")
    }

    fun sanitizeIdSegment(raw: String, fallback: String): String {
        val clean = raw.replace(Regex("[^a-zA-Z0-9_-]"), "")
        return clean.ifBlank { fallback }
    }

    private fun deriveKey(password: String, salt: ByteArray): SecretKeySpec {
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val spec = PBEKeySpec(password.toCharArray(), salt, ITERATIONS, KEY_BITS)
        val encoded = factory.generateSecret(spec).encoded
        return SecretKeySpec(encoded, "AES")
    }
}
