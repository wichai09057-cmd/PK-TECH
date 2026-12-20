package com.pktech.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * Small on-device persistence layer for the current MVP.
 * Data stays on this device; this is not cloud sync or account security.
 */
internal object LocalStore {
    private const val PREFS = "pktech_local_store"
    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun saveJobs(context: Context, values: List<Job>) {
        val array = JSONArray()
        values.forEach { array.put(JSONObject().put("customer", it.customer).put("site", it.site).put("detail", it.detail).put("team", it.team).put("status", it.status)) }
        prefs(context).edit().putString("jobs", array.toString()).apply()
    }
    fun loadJobs(context: Context): List<Job> = read(context, "jobs") { Job(it.getString("customer"), it.getString("site"), it.getString("detail"), it.getString("team"), it.getString("status")) }

    fun saveCustomers(context: Context, values: List<Customer>) {
        val array = JSONArray()
        values.forEach { array.put(JSONObject().put("name", it.name).put("phone", it.phone).put("address", it.address)) }
        prefs(context).edit().putString("customers", array.toString()).apply()
    }
    fun loadCustomers(context: Context): List<Customer> = read(context, "customers") { Customer(it.getString("name"), it.getString("phone"), it.getString("address")) }

    fun saveMembers(context: Context, values: List<Member>) {
        val array = JSONArray()
        values.forEach { array.put(JSONObject().put("name", it.name).put("role", it.role).put("phone", it.phone)) }
        prefs(context).edit().putString("members", array.toString()).apply()
    }
    fun loadMembers(context: Context): List<Member> = read(context, "members") { Member(it.getString("name"), it.getString("role"), it.getString("phone")) }

    fun saveMoney(context: Context, values: List<Money>) {
        val array = JSONArray()
        values.forEach { array.put(JSONObject().put("title", it.title).put("amount", it.amount).put("type", it.type)) }
        prefs(context).edit().putString("money", array.toString()).apply()
    }
    fun loadMoney(context: Context): List<Money> = read(context, "money") { Money(it.getString("title"), it.getDouble("amount"), it.getString("type")) }

    private inline fun <T> read(context: Context, key: String, decode: (JSONObject) -> T): List<T> {
        val raw = prefs(context).getString(key, null) ?: return emptyList()
        return try {
            val array = JSONArray(raw)
            (0 until array.length()).mapNotNull { index ->
                try { decode(array.getJSONObject(index)) } catch (_: Exception) { null }
            }
        } catch (_: Exception) { emptyList() }
    }
}
