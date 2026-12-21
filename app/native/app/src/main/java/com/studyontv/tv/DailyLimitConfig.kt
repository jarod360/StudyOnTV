package com.studyontv.tv

import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar

/** JSON boundary for the opt-in weekday vs weekend/parent-entered-holiday cap. */
internal object DailyLimitConfig {
    fun dates(config: JSONObject): List<String> {
        val raw = config.optJSONArray("holidayDates") ?: return emptyList()
        return (0 until raw.length()).mapNotNull {
            raw.optString(it).takeIf { date -> DailyLimitPolicy.validDate(date) }
        }
    }

    fun minutes(config: JSONObject, localDay: Calendar = Calendar.getInstance()): Int =
        DailyLimitPolicy.resolve(config.getInt("dailyMinutes"),
            config.optBoolean("weekendDailyEnabled", false),
            config.optInt("weekendDailyMinutes", 60), localDay, dates(config))

    fun merge(input: JSONObject, next: JSONObject) {
        if (input.has("weekendDailyEnabled"))
            next.put("weekendDailyEnabled", input.getBoolean("weekendDailyEnabled"))
        if (input.has("holidayDates")) {
            val raw = input.getJSONArray("holidayDates")
            require(raw.length() <= 366) { "手动节假日最多 366 个日期" }
            val unique = linkedSetOf<String>()
            for (i in 0 until raw.length()) {
                val value = raw.get(i)
                require(value is String && DailyLimitPolicy.validDate(value)) {
                    "节假日请使用有效的 YYYY-MM-DD 日期（2000–2100 年）"
                }
                unique.add(value)
            }
            next.put("holidayDates", JSONArray(unique.toList()))
        }
    }
}
