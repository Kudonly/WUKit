package com.wyutools.app.learning

import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.roundToInt

/** 移动端教务 `/appapi/Studentxxqk/xxqkdatas` 的响应解析。 */
internal object LearningParser {
    fun parse(raw: String): LearningData {
        val root = runCatching { JSONObject(raw.trim()) }.getOrNull()
            ?: return LearningData(emptyList())
        val list = root.optJSONArray("xxqkList") ?: return LearningData(emptyList())
        val blocks = ArrayList<LearningBlock>(list.length())
        for (index in 0 until list.length()) {
            val entry = list.optJSONObject(index) ?: continue
            blocks += parseBlock(entry)
        }
        return LearningData(blocks = blocks)
    }

    private fun parseBlock(entry: JSONObject): LearningBlock {
        val requirements = ArrayList<LearningRequirement>()
        val cont = entry.optJSONArray("cont") ?: JSONArray()
        for (i in 0 until cont.length()) {
            val item = cont.optJSONObject(i) ?: continue
            val name = item.text("tjmc") ?: continue
            val earned = item.text("tjz").orEmpty()
            val required = item.text("yqxf").orEmpty()
            val earnedValue = earned.toDoubleOrNull() ?: 0.0
            val requiredValue = required.toDoubleOrNull() ?: 0.0
            val percent = if (requiredValue <= 0.0) {
                0f
            } else {
                (earnedValue / requiredValue * 100.0).coerceIn(0.0, 100.0).toFloat()
            }
            requirements += LearningRequirement(
                name = name,
                earned = earned,
                required = required,
                percent = percent,
                percentLabel = "${percent.roundToInt()}%",
            )
        }
        return LearningBlock(
            statTime = entry.text("cjsj"),
            major = entry.text("syzymc").orEmpty(),
            planType = entry.text("jhlxmc"),
            requirements = requirements,
        )
    }

    private fun JSONObject.text(vararg names: String): String? {
        for (name in names) {
            val value = optString(name).trim()
            if (value.isEmpty()) continue
            if (value.equals("null", ignoreCase = true)) continue
            if (value.equals("undefined", ignoreCase = true)) continue
            return value
        }
        return null
    }
}
