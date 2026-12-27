package com.classgap.bupt.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

data class Credentials(val userNo: String, val password: String)

/**
 * 账号密码仅保存在本机 SharedPreferences 中，并使用 Android Keystore 内的
 * AES-256-GCM 密钥加密。密钥不可导出；备份已通过 allowBackup=false 禁用。
 */
class SecureCredentialsStore(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    @Synchronized
    fun save(userNo: String, password: String): Boolean {
        return try {
            val encryptedUser = encrypt(userNo)
            val encryptedPassword = encrypt(password)
            prefs.edit()
                .putString(KEY_USER, encryptedUser)
                .putString(KEY_PASSWORD, encryptedPassword)
                .commit()
        } catch (_: Exception) {
            false
        }
    }

    @Synchronized
    fun load(): Credentials? {
        val encryptedUser = prefs.getString(KEY_USER, null) ?: return null
        val encryptedPassword = prefs.getString(KEY_PASSWORD, null) ?: run {
            clear()
            return null
        }
        val user = decrypt(encryptedUser)
        val password = decrypt(encryptedPassword)
        if (user.isNullOrEmpty() || password.isNullOrEmpty()) {
            clear()
            return null
        }
        return Credentials(user, password)
    }

    @Synchronized
    fun saveCloudCookies(rawJson: String): Boolean {
        return try {
            prefs.edit().putString(KEY_CLOUD_COOKIES, encrypt(rawJson)).commit()
        } catch (_: Exception) {
            false
        }
    }

    @Synchronized
    fun loadCloudCookies(): String? {
        val encrypted = prefs.getString(KEY_CLOUD_COOKIES, null) ?: return null
        val value = decrypt(encrypted)
        if (value.isNullOrBlank()) {
            prefs.edit().remove(KEY_CLOUD_COOKIES).commit()
            return null
        }
        return value
    }

    @Synchronized
    fun clearCloudCookies() {
        prefs.edit().remove(KEY_CLOUD_COOKIES).commit()
    }

    @Synchronized
    fun saveCloudCredentials(userNo: String, password: String): Boolean {
        if (userNo.isBlank() || password.isEmpty()) return false
        return try {
            val encryptedUser = encrypt(userNo.trim())
            val encryptedPassword = encrypt(password)
            prefs.edit()
                .putString(KEY_CLOUD_USER, encryptedUser)
                .putString(KEY_CLOUD_PASSWORD, encryptedPassword)
                .commit()
        } catch (_: Exception) {
            false
        }
    }

    @Synchronized
    fun loadCloudCredentials(): Credentials? {
        val encryptedUser = prefs.getString(KEY_CLOUD_USER, null) ?: return null
        val encryptedPassword = prefs.getString(KEY_CLOUD_PASSWORD, null) ?: run {
            clearCloudCredentials()
            return null
        }
        val user = decrypt(encryptedUser)
        val password = decrypt(encryptedPassword)
        if (user.isNullOrEmpty() || password.isNullOrEmpty()) {
            clearCloudCredentials()
            return null
        }
        return Credentials(user, password)
    }

    @Synchronized
    fun clearCloudCredentials() {
        prefs.edit().remove(KEY_CLOUD_USER).remove(KEY_CLOUD_PASSWORD).commit()
    }

    @Synchronized
    fun clear() {
        prefs.edit()
            .remove(KEY_USER)
            .remove(KEY_PASSWORD)
            .remove(KEY_CLOUD_COOKIES)
            .remove(KEY_CLOUD_USER)
            .remove(KEY_CLOUD_PASSWORD)
            .commit()
    }

    private fun encrypt(plain: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val iv = cipher.iv
        val ciphertext = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        return "$VERSION:" +
            Base64.encodeToString(iv, Base64.NO_WRAP) + ":" +
            Base64.encodeToString(ciphertext, Base64.NO_WRAP)
    }

    private fun decrypt(encoded: String): String? {
        return try {
            val parts = encoded.split(':', limit = 3)
            if (parts.size != 3 || parts[0] != VERSION) return null
            val iv = Base64.decode(parts[1], Base64.NO_WRAP)
            val ciphertext = Base64.decode(parts[2], Base64.NO_WRAP)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(128, iv))
            String(cipher.doFinal(ciphertext), Charsets.UTF_8)
        } catch (_: Exception) {
            null
        }
    }

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        (keyStore.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .setRandomizedEncryptionRequired(true)
            .build()
        generator.init(spec)
        return generator.generateKey()
    }

    private companion object {
        const val PREFS_NAME = "classgap_secure_auth"
        const val KEY_USER = "encrypted_user"
        const val KEY_PASSWORD = "encrypted_password"
        const val KEY_CLOUD_COOKIES = "encrypted_cloud_cookies"
        const val KEY_CLOUD_USER = "encrypted_cloud_user"
        const val KEY_CLOUD_PASSWORD = "encrypted_cloud_password"
        const val KEY_ALIAS = "classgap_credentials_aes_key"
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val VERSION = "v1"
    }
}

/**
 * 本机非敏感偏好与当日空教室缓存。缓存不含账号、密码或 token。
 */
class LocalStore(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun favorites(): Set<String> = prefs.getStringSet(KEY_FAVORITES, emptySet())?.toSet() ?: emptySet()

    fun saveFavorites(values: Set<String>) {
        prefs.edit().putStringSet(KEY_FAVORITES, values.toSet()).apply()
    }

    fun lastCampusId(): String? = prefs.getString(KEY_LAST_CAMPUS, null)

    fun saveLastCampusId(campusId: String) {
        prefs.edit().putString(KEY_LAST_CAMPUS, campusId).apply()
    }

    fun saveCampusData(data: CampusDayData) {
        val rooms = JSONArray()
        for (room in data.rooms) {
            rooms.put(
                JSONObject()
                    .put("id", room.id)
                    .put("building", room.building)
                    .put("roomNo", room.roomNo)
                    .put("capacity", room.capacity ?: JSONObject.NULL)
                    .put("slots", JSONArray(room.availableSlots.sorted())),
            )
        }
        val root = JSONObject()
            .put("campusId", data.campusId)
            .put("date", data.date)
            .put("fetchedAt", data.fetchedAt)
            .put("rooms", rooms)
        prefs.edit().putString(dataKey(data.campusId), root.toString()).apply()
    }

    fun loadCampusData(campusId: String, expectedDate: String): CampusDayData? {
        val raw = prefs.getString(dataKey(campusId), null) ?: return null
        return try {
            val root = JSONObject(raw)
            if (root.optString("campusId") != campusId) return null
            if (root.optString("date") != expectedDate) return null
            val roomsJson = root.optJSONArray("rooms") ?: return null
            val rooms = ArrayList<Room>(roomsJson.length())
            for (i in 0 until roomsJson.length()) {
                val item = roomsJson.optJSONObject(i) ?: continue
                val slotsJson = item.optJSONArray("slots") ?: JSONArray()
                val slots = sortedSetOf<Int>()
                for (j in 0 until slotsJson.length()) {
                    val value = slotsJson.optInt(j, -1)
                    if (value in SlotTimes.all.indices) slots += value
                }
                val capacity = if (item.has("capacity") && !item.isNull("capacity")) {
                    item.optInt("capacity").takeIf { it > 0 }
                } else {
                    null
                }
                rooms += Room(
                    id = item.optString("id"),
                    building = item.optString("building"),
                    roomNo = item.optString("roomNo"),
                    capacity = capacity,
                    availableSlots = slots.toSet(),
                )
            }
            CampusDayData(
                campusId = campusId,
                date = expectedDate,
                fetchedAt = root.optLong("fetchedAt"),
                rooms = rooms,
            )
        } catch (_: Exception) {
            null
        }
    }

    fun assignmentReminderEnabled(): Boolean = prefs.getBoolean(KEY_REMINDER_ENABLED, true)

    fun setAssignmentReminderEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_REMINDER_ENABLED, enabled).apply()
    }

    fun cloudAutoLoginEnabled(): Boolean = prefs.getBoolean(KEY_CLOUD_AUTO_LOGIN, true)

    fun setCloudAutoLoginEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_CLOUD_AUTO_LOGIN, enabled).apply()
    }

    fun lastReminderSignature(): String? = prefs.getString(KEY_REMINDER_SIGNATURE, null)

    fun lastReminderAt(): Long = prefs.getLong(KEY_REMINDER_AT, 0L)

    fun saveReminderSignature(signature: String, at: Long) {
        prefs.edit()
            .putString(KEY_REMINDER_SIGNATURE, signature)
            .putLong(KEY_REMINDER_AT, at)
            .apply()
    }

    fun clearClassroomCache() {
        val editor = prefs.edit()
        for (key in prefs.all.keys) {
            if (key.startsWith(DATA_PREFIX)) editor.remove(key)
        }
        editor.commit()
    }

    fun clearAll() {
        prefs.edit().clear().commit()
    }

    private fun dataKey(campusId: String): String = "$DATA_PREFIX$campusId"

    private companion object {
        const val PREFS_NAME = "classgap_local"
        const val KEY_FAVORITES = "favorites"
        const val KEY_LAST_CAMPUS = "last_campus_id"
        const val DATA_PREFIX = "classrooms_"
        const val KEY_REMINDER_ENABLED = "assignment_reminder_enabled"
        const val KEY_CLOUD_AUTO_LOGIN = "cloud_auto_login"
        const val KEY_REMINDER_SIGNATURE = "assignment_reminder_signature"
        const val KEY_REMINDER_AT = "assignment_reminder_at"
    }
}