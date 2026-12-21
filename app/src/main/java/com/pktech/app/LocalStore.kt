package com.pktech.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.spec.GCMParameterSpec

/**
 * Small on-device persistence layer for the current MVP.
 * Data stays on this device; this is not cloud sync or account security.
 */
internal object LocalStore {
    private const val PREFS = "pktech_local_store"
    private const val KEY_ALIAS = "pktech_local_data_key_v1"
    private const val ENCRYPTED_PREFIX = "enc:"
    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    // AES-256-GCM key is generated and kept in Android Keystore, not in preferences.
    private fun key(): java.security.Key {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        store.getKey(KEY_ALIAS, null)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            ).setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .setRandomizedEncryptionRequired(true)
                .build()
        )
        return generator.generateKey()
    }

    private fun encrypt(plain: String): String {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key())
        val encrypted = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        return ENCRYPTED_PREFIX + Base64.encodeToString(cipher.iv + encrypted, Base64.NO_WRAP)
    }

    private fun decrypt(stored: String): String {
        require(stored.startsWith(ENCRYPTED_PREFIX))
        val packed = Base64.decode(stored.removePrefix(ENCRYPTED_PREFIX), Base64.NO_WRAP)
        require(packed.size > 12)
        val iv = packed.copyOfRange(0, 12)
        val encrypted = packed.copyOfRange(12, packed.size)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, iv))
        return String(cipher.doFinal(encrypted), Charsets.UTF_8)
    }

    private fun put(context: Context, key: String, array: JSONArray) {
        runCatching { encrypt(array.toString()) }.getOrNull()?.let { value ->
            prefs(context).edit().putString(key, value).apply()
        }
    }

    fun saveJobs(context: Context, values: List<Job>) {
        val array = JSONArray()
        values.forEach { array.put(JSONObject().put("customer", it.customer).put("site", it.site).put("detail", it.detail).put("team", it.team).put("status", it.status)) }
        put(context, "jobs", array)
    }
    fun loadJobs(context: Context): List<Job> = read(context, "jobs") { Job(it.getString("customer"), it.getString("site"), it.getString("detail"), it.getString("team"), it.getString("status")) }

    fun saveCustomers(context: Context, values: List<Customer>) {
        val array = JSONArray()
        values.forEach { array.put(JSONObject().put("name", it.name).put("phone", it.phone).put("address", it.address).put("lineId", it.lineId).put("otherContact", it.otherContact).put("mapUrl", it.mapUrl)) }
        put(context, "customers", array)
    }
    fun loadCustomers(context: Context): List<Customer> = read(context, "customers") { Customer(it.optString("name"), it.optString("phone"), it.optString("address"), it.optString("lineId"), it.optString("otherContact"), it.optString("mapUrl")) }

    fun saveMembers(context: Context, values: List<Member>) {
        val array = JSONArray()
        values.forEach { array.put(JSONObject().put("name", it.name).put("role", it.role).put("phone", it.phone).put("lineId", it.lineId)) }
        put(context, "members", array)
    }
    fun loadMembers(context: Context): List<Member> = read(context, "members") { Member(it.optString("name"), it.optString("role"), it.optString("phone"), it.optString("lineId")) }

    fun saveMoney(context: Context, values: List<Money>) {
        val array = JSONArray()
        values.forEach { array.put(JSONObject().put("title", it.title).put("amount", it.amount).put("type", it.type)) }
        put(context, "money", array)
    }
    fun loadMoney(context: Context): List<Money> = read(context, "money") { Money(it.getString("title"), it.getDouble("amount"), it.getString("type")) }

    fun saveWageSettings(context: Context, settings: WageSettings): Boolean {
        val obj = JSONObject().put("mode", settings.mode).put("standardRate", settings.standardRate)
        val rates = JSONObject()
        settings.employeeRates.forEach { (name, rate) -> rates.put(name, rate) }
        obj.put("employeeRates", rates)
        return runCatching {
            val encrypted = encrypt(obj.toString())
            prefs(context).edit().putString("wage_settings", encrypted).commit()
        }.getOrDefault(false)
    }
    fun loadWageSettings(context: Context): WageSettings {
        val stored = prefs(context).getString("wage_settings", null) ?: return WageSettings()
        return runCatching {
            val raw = if (stored.startsWith(ENCRYPTED_PREFIX)) decrypt(stored) else stored
            val obj = JSONObject(raw)
            val rates = obj.optJSONObject("employeeRates") ?: JSONObject()
            val map = mutableMapOf<String, Double>()
            rates.keys().forEach { key -> map[key] = rates.optDouble(key, 0.0) }
            WageSettings(obj.optString("mode", "รายบุคคล"), obj.optDouble("standardRate", 0.0), map)
        }.getOrDefault(WageSettings())
    }
    fun saveAttendance(context: Context, values: List<AttendanceRecord>) {
        val array = JSONArray()
        values.forEach { array.put(JSONObject().put("employeeName", it.employeeName).put("date", it.date).put("status", it.status).put("otHours", it.otHours).put("extra", it.extra).put("advance", it.advance).put("deduction", it.deduction)) }
        put(context, "attendance_records", array)
    }
    fun loadAttendance(context: Context): List<AttendanceRecord> = read(context, "attendance_records") {
        AttendanceRecord(it.optString("employeeName"), it.optString("date"), it.optString("status", "ทำงาน"), it.optDouble("otHours", 0.0), it.optDouble("extra", 0.0), it.optDouble("advance", 0.0), it.optDouble("deduction", 0.0))
    }

    private inline fun <T> read(context: Context, key: String, decode: (JSONObject) -> T): List<T> {
        val stored = prefs(context).getString(key, null) ?: return emptyList()
        val raw = try {
            if (stored.startsWith(ENCRYPTED_PREFIX)) decrypt(stored)
            else {
                // One-time migration of records written by the previous unencrypted app build.
                runCatching { encrypt(stored) }.getOrNull()?.let { prefs(context).edit().putString(key, it).apply() }
                stored
            }
        } catch (_: Exception) { return emptyList() }
        return try {
            val array = JSONArray(raw)
            (0 until array.length()).mapNotNull { index ->
                try { decode(array.getJSONObject(index)) } catch (_: Exception) { null }
            }
        } catch (_: Exception) { emptyList() }
    }
}
