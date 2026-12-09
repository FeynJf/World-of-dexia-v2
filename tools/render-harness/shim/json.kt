package org.json
class JSONObject(val m: MutableMap<String, Any> = HashMap()) {
    fun optString(k: String): String = (m[k] ?: "").toString(); fun optLong(k: String): Long = (m[k] as? Number)?.toLong() ?: 0L; fun optInt(k: String): Int = (m[k] as? Number)?.toInt() ?: 0
}
