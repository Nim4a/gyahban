package ir.gyahban.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.Calendar

object Jalali {
    private val MONTHS = listOf(
        "فروردین", "اردیبهشت", "خرداد", "تیر", "مرداد", "شهریور",
        "مهر", "آبان", "آذر", "دی", "بهمن", "اسفند"
    )
    private val BREAKS = listOf(-61, 9, 38, 199, 426, 686, 756, 818, 1111, 1181, 1210, 1635, 2060, 2097, 2121, 2135, 2140, 2145, 2247)

    private fun jalCal(jy: Int): IntArray {
        val gy = jy + 621
        var leapJ = -14
        var jp = BREAKS[0]
        var jump = 0
        var i = 1
        while (i < BREAKS.size) {
            val jm = BREAKS[i]
            jump = jm - jp
            if (jy < jm) break
            leapJ += (jump / 33) * 8 + ((jump % 33) + 3) / 4
            jp = jm
            i++
        }
        var n = jy - jp
        leapJ += (n / 33) * 8 + ((n % 33) + 3) / 4
        if (jump % 33 == 4 && jump - n == 4) leapJ += 1
        val leapG = gy / 4 - (((gy / 100) + 1) * 3) / 4 - 150
        val march = 20 + leapJ - leapG
        if (jump - n < 6) n = n - jump + ((jump + 4) / 33) * 33
        var leap = ((n + 1) % 33 - 1) % 4
        if (leap == -1) leap = 4
        return intArrayOf(leap, gy, march)
    }

    fun isLeap(jy: Int): Boolean = jalCal(jy)[0] == 0

    fun monthDays(jy: Int, jm: Int): Int {
        val base = when (jm) {
            in 1..6 -> 31
            in 7..11 -> 30
            else -> 29
        }
        return base + if (jm == 12 && isLeap(jy)) 1 else 0
    }

    fun monthName(jm: Int): String = MONTHS[jm - 1]
    fun monthNames(): List<String> = MONTHS

    private fun calAt(gy: Int, gm1: Int, gd: Int): Calendar {
        val c = Calendar.getInstance()
        c.clear()
        c.set(gy, gm1, gd, 12, 0, 0)
        return c
    }

    fun toGregorian(jy: Int, jm: Int, jd: Int): IntArray {
        val r = jalCal(jy)
        val dayOfYear = if (jm <= 6) (jm - 1) * 31 + (jd - 1) else 186 + (jm - 7) * 30 + (jd - 1)
        val c = calAt(r[1], 2, r[2])
        c.add(Calendar.DAY_OF_YEAR, dayOfYear)
        return intArrayOf(c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH))
    }

    fun toMillis(jy: Int, jm: Int, jd: Int): Long {
        val g = toGregorian(jy, jm, jd)
        val c = Calendar.getInstance()
        c.clear()
        c.set(g[0], g[1] - 1, g[2], 9, 0, 0)
        return c.timeInMillis
    }

    fun toJalaali(gy: Int, gm: Int, gd: Int): IntArray {
        val c = calAt(gy, gm - 1, gd)
        var jy = gy - 621
        var r = jalCal(jy)
        var start = calAt(r[1], 2, r[2])
        var diff = ((c.timeInMillis - start.timeInMillis) / 86400000L).toInt()
        if (diff < 0) {
            jy -= 1
            r = jalCal(jy)
            start = calAt(r[1], 2, r[2])
            diff = ((c.timeInMillis - start.timeInMillis) / 86400000L).toInt()
        }
        val jm: Int
        val jd: Int
        if (diff < 186) {
            jm = diff / 31 + 1
            jd = diff % 31 + 1
        } else {
            val d2 = diff - 186
            jm = d2 / 30 + 7
            jd = d2 % 30 + 1
        }
        return intArrayOf(jy, jm, jd)
    }

    fun fromMillis(millis: Long): IntArray {
        val c = Calendar.getInstance()
        c.timeInMillis = millis
        return toJalaali(c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH))
    }

    fun todayJalaali(): IntArray {
        val g = todayGregorian()
        return toJalaali(g[0], g[1], g[2])
    }

    fun todayGregorian(): IntArray {
        val c = Calendar.getInstance()
        return intArrayOf(c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH))
    }

    fun format(millis: Long): String {
        val j = fromMillis(millis)
        return "${toFa(j[0].toString())} ${MONTHS[j[1] - 1]} ${toFa(j[2].toString())}"
    }

    fun toFa(s: String): String {
        val sb = StringBuilder()
        for (ch in s) sb.append(when (ch) {
            in '0'..'9' -> ('\u06F0' + (ch - '0'))
            else -> ch
        })
        return sb.toString()
    }

    fun toEn(s: String): String {
        val sb = StringBuilder()
        for (ch in s) sb.append(when (ch) {
            in '\u06F0'..'\u06F9' -> ('0' + (ch - '\u06F0'))
            in '\u0660'..'\u0669' -> ('0' + (ch - '\u0660'))
            else -> ch
        })
        return sb.toString()
    }
}

/** پروفایل گیاهِ کاربر — با اطلاعات کامل و پیشنهادهای نگهداری */
data class Plant(
    var id: Long = 0,
    var name: String = "",
    var customName: String = "",
    var latin: String = "",
    var family: String = "",
    var light: String = "",
    var lightDetail: String = "",
    var water: String = "",
    var waterDetail: String = "",
    var humidity: String = "",
    var temp: String = "",
    var soil: String = "",
    var fertilizer: String = "",
    var pruning: String = "",
    var toxicity: String = "",
    var tips: String = "",
    /** پیشنهادهای عملیاتی: کوددهی / هرس / تعویض گلدان / مه‌پاشی */
    var fertSuggestion: String = "",
    var pruneSuggestion: String = "",
    var repotSuggestion: String = "",
    var mistSuggestion: String = "",
    var addedAt: Long = 0,
    var room: String = "",
    var notes: String = "",
    var photoPath: String = "",
    var identifySource: String = "", // camera | gallery | catalog | manual
    var confidence: Int = 0,
    var seed: Int = 0
) {
    fun displayName(): String = if (customName.isNotBlank()) customName else name

    fun toJson(): JSONObject {
        val o = JSONObject()
        o.put("id", id); o.put("name", name); o.put("customName", customName)
        o.put("latin", latin); o.put("family", family)
        o.put("light", light); o.put("lightDetail", lightDetail)
        o.put("water", water); o.put("waterDetail", waterDetail); o.put("humidity", humidity)
        o.put("temp", temp); o.put("soil", soil); o.put("fertilizer", fertilizer)
        o.put("pruning", pruning); o.put("toxicity", toxicity); o.put("tips", tips)
        o.put("fertSuggestion", fertSuggestion); o.put("pruneSuggestion", pruneSuggestion)
        o.put("repotSuggestion", repotSuggestion); o.put("mistSuggestion", mistSuggestion)
        o.put("addedAt", addedAt); o.put("room", room); o.put("notes", notes)
        o.put("photoPath", photoPath); o.put("identifySource", identifySource)
        o.put("confidence", confidence); o.put("seed", seed)
        return o
    }

    companion object {
        fun fromJson(o: JSONObject): Plant {
            val p = Plant()
            p.id = o.optLong("id"); p.name = o.optString("name"); p.customName = o.optString("customName")
            p.latin = o.optString("latin"); p.family = o.optString("family")
            p.light = o.optString("light"); p.lightDetail = o.optString("lightDetail")
            p.water = o.optString("water"); p.waterDetail = o.optString("waterDetail")
            p.humidity = o.optString("humidity"); p.temp = o.optString("temp")
            p.soil = o.optString("soil"); p.fertilizer = o.optString("fertilizer")
            p.pruning = o.optString("pruning"); p.toxicity = o.optString("toxicity")
            p.tips = o.optString("tips")
            p.fertSuggestion = o.optString("fertSuggestion"); p.pruneSuggestion = o.optString("pruneSuggestion")
            p.repotSuggestion = o.optString("repotSuggestion"); p.mistSuggestion = o.optString("mistSuggestion")
            p.addedAt = o.optLong("addedAt"); p.room = o.optString("room"); p.notes = o.optString("notes")
            p.photoPath = o.optString("photoPath"); p.identifySource = o.optString("identifySource")
            p.confidence = o.optInt("confidence"); p.seed = o.optInt("seed")
            return p
        }
    }
}

object Store {
    private fun file(ctx: Context): File = File(ctx.filesDir, "gyahban_plants_v2.json")

    fun loadPlants(ctx: Context): MutableList<Plant> {
        val f = file(ctx)
        if (!f.exists()) {
            // مهاجرت از نسخه قبلی (اگر بود)
            val old = File(ctx.filesDir, "gyahban_data.json")
            if (old.exists()) {
                try {
                    val root = JSONObject(old.readText())
                    val arr = root.optJSONArray("plants") ?: JSONArray()
                    val list = mutableListOf<Plant>()
                    for (i in 0 until arr.length()) list.add(Plant.fromJson(arr.getJSONObject(i)))
                    save(ctx, list)
                    return list
                } catch (e: Exception) {
                    return mutableListOf()
                }
            }
            return mutableListOf()
        }
        return try {
            val root = JSONObject(f.readText())
            val arr = root.optJSONArray("plants") ?: JSONArray()
            val list = mutableListOf<Plant>()
            for (i in 0 until arr.length()) list.add(Plant.fromJson(arr.getJSONObject(i)))
            list
        } catch (e: Exception) {
            mutableListOf()
        }
    }

    fun save(ctx: Context, plants: List<Plant>) {
        try {
            val root = JSONObject()
            val pa = JSONArray()
            for (p in plants) pa.put(p.toJson())
            root.put("plants", pa)
            root.put("version", 2)
            // Atomic write: temp file + rename. If the process dies mid-write,
            // the previous file stays intact instead of being truncated to
            // empty/partial (which used to silently delete every plant).
            val tmp = File(ctx.filesDir, "gyahban_plants_v2.json.tmp")
            tmp.writeText(root.toString())
            if (!tmp.renameTo(file(ctx))) {
                file(ctx).writeText(root.toString())
                tmp.delete()
            }
        } catch (e: Exception) {
        }
    }
}

fun fmtDate(millis: Long): String = Jalali.format(millis)
fun fmtNum(n: Int): String = Jalali.toFa(n.toString())
