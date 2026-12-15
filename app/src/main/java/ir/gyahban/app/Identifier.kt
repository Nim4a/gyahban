package ir.gyahban.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL

/** نتیجه تشخیص گیاه از سرویس آنلاین */
data class IdentifyResult(
    var latin: String = "",
    var commonName: String = "",
    var confidence: Int = 0,
    var family: String = ""
)

/** تشخیص گیاه با عکس — سرویس Plant.id (کلید کاربر در تنظیمات) + fallback آفلاین */
object Identifier {

    fun loadUriBitmap(ctx: Context, uri: Uri, maxSize: Int = 1200): Bitmap? {
        return try {
            val input = ctx.contentResolver.openInputStream(uri) ?: return null
            val bmp = BitmapFactory.decodeStream(input)
            input.close()
            if (bmp == null) return null
            val scale = maxOf(bmp.width, bmp.height).toFloat() / maxSize
            if (scale <= 1f) bmp else Bitmap.createScaledBitmap(
                bmp, (bmp.width / scale).toInt().coerceAtLeast(1),
                (bmp.height / scale).toInt().coerceAtLeast(1), true
            )
        } catch (e: Exception) {
            null
        }
    }

    fun bitmapToBase64(bmp: Bitmap): String {
        val out = ByteArrayOutputStream()
        bmp.compress(Bitmap.CompressFormat.JPEG, 82, out)
        return Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    }

    var lastError: String = ""
    private const val APIv3 = "https://plant.id/api/v3/identification?details=common_names,taxonomy,url,description"

    fun identifyWithApiKey(ctx: Context, base64: String): IdentifyResult? {
        val key = ctx.getSharedPreferences("gyahban_settings", Context.MODE_PRIVATE)
            .getString("plant_api_key", "")?.trim() ?: ""
        if (key.isEmpty()) { lastError = "کلیدی در تنظیمات نیست"; return null }
        return try {
            // Plant.id v3: فقط images (base64 یا URL) + مختصات اختیاری؛ جزئیات از کوئری می‌آید، organs/plant_details حذف شده‌اند
            val body = JSONObject()
            body.put("images", org.json.JSONArray().put(base64))
            body.put("latitude", 35.6892)
            body.put("longitude", 51.3890)
            val conn = (URL(APIv3).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("Api-Key", key)
                doOutput = true
                connectTimeout = 25000
                readTimeout = 30000
            }
            conn.outputStream.use { it.write(body.toString().toByteArray()) }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader()?.readText() ?: run { lastError = "پاسخ خالی سرویس (کد ${code})"; return null }
            conn.disconnect()
            android.util.Log.w("Gyahban", "Plant.id v3 HTTP $code: ${text.take(300)}")
            if (code !in 200..299) {
                lastError = when (code) {
                    401, 403 -> "کلید رد شد (کد $code)؛ کلید Plant.id را بررسی کن"
                    429 -> "کلید معتبر است ولی سهمیه تمام شده (429)"
                    else -> "سرویس Plant.id خطای $code داد: ${text.take(120)}"
                }
                return null
            }
            parsePlantIdResponse(text)
        } catch (e: Exception) {
            lastError = "اتصال به Plant.id ناموفق: " + (e.message ?: e.javaClass.simpleName)
            null
        }
    }

    /** تست اتصال و اعتبار کلید — برای دکمه «تست اتصال» در تنظیمات */
    fun testKey(ctx: Context, key: String): String {
        val k = key.trim()
        if (k.isEmpty()) return "کلیدی وارد نشده"
        return try {
            val conn = (URL(APIv3).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("Api-Key", k)
                doOutput = true
                connectTimeout = 15000
                readTimeout = 20000
            }
            val small = JSONObject().apply {
                put("images", org.json.JSONArray().put("https://plant.id/static/oak.jpg"))
            }
            conn.outputStream.use { it.write(small.toString().toByteArray()) }
            val code = conn.responseCode
            val respBody = (if (code in 200..299) conn.inputStream else conn.errorStream)?.bufferedReader()?.readText() ?: ""
            conn.disconnect()
            android.util.Log.w("Gyahban", "testKey v3 HTTP $code: ${respBody.take(200)}")
            when {
                code in 200..299 -> "اتصال برقرار و کلید معتبر است"
                code == 401 || code == 403 -> "کلید رد شد (کد $code)؛ کلید Plant.id را بررسی کن"
                code == 429 -> "کلید معتبر است ولی سهمیه تمام شده (429)"
                else -> "سرویس کد $code برگرداند: ${respBody.take(120)}"
            }
        } catch (e: Exception) {
            "اتصال ناموفق: " + (e.message ?: e.javaClass.simpleName)
        }
    }

    fun parsePlantIdResponse(json: String): IdentifyResult? {
        return try {
            val root = JSONObject(json)
            // v3: result.classification.suggestions[].{name,probability,details:{taxonomy,common_names}}
            val result = root.optJSONObject("result") ?: return null
            val classification = result.optJSONObject("classification") ?: return null
            val suggestions = classification.optJSONArray("suggestions") ?: return null
            if (suggestions.length() == 0) return null
            val best = suggestions.getJSONObject(0)
            val r = IdentifyResult()
            r.latin = best.optString("name")
            r.confidence = (best.optDouble("probability", 0.0) * 100).toInt().coerceIn(0, 100)
            val details = best.optJSONObject("details")
            if (details != null) {
                val cn = details.optJSONArray("common_names")
                if (cn != null && cn.length() > 0) r.commonName = cn.getString(0)
                val tax = details.optJSONObject("taxonomy")
                if (tax != null) {
                    // taxonomy در v3 آبجکت است؛ خانواده را از آن می‌خوانیم، وگرنه رشته
                    r.family = tax.optString("family").ifBlank { tax.optString("order").ifBlank { tax.toString() } }
                } else {
                    r.family = details.optString("taxonomy", "")
                }
            }
            if (r.latin.isBlank() && r.commonName.isNotBlank()) r.latin = r.commonName
            if (r.latin.isBlank()) null else r
        } catch (e: Exception) {
            null
        }
    }

    /** حدس آفلاین بر اساس رنگ غالب و بافت عکس — جایگزین تشخیص واقعی وقتی API key نیست */
    fun offlineGuess(bmp: Bitmap): IdentifyResult {
        val w = bmp.width; val h = bmp.height
        if (w < 4 || h < 4) return IdentifyResult("نامشخص", "", 20)
        var rSum = 0L; var gSum = 0L; var bSum = 0L; var greenPx = 0; var brightPx = 0; var count = 0
        var edgeSum = 0L; var edgeCount = 0
        val stepX = maxOf(1, w / 60); val stepY = maxOf(1, h / 60)
        var y = 0
        while (y < h) {
            var x = 0
            while (x < w) {
                val px = bmp.getPixel(x, y)
                val r = android.graphics.Color.red(px)
                val g = android.graphics.Color.green(px)
                val b = android.graphics.Color.blue(px)
                rSum += r; gSum += g; bSum += b
                val mx = maxOf(r, maxOf(g, b)); val mn = minOf(r, minOf(g, b))
                if (g > r + 12 && g > b + 12) greenPx++
                if ((r + g + b) / 3 > 170) brightPx++
                if (x + 4 < w && y + 4 < h) {
                    val px2 = bmp.getPixel(x + 4, y)
                    edgeSum += kotlin.math.abs(r - android.graphics.Color.red(px2)) +
                        kotlin.math.abs(g - android.graphics.Color.green(px2))
                    edgeCount++
                }
                count++
                x += stepX
            }
            y += stepY
        }
        if (count == 0) return IdentifyResult("نامشخص", "", 20)
        val greenFrac = greenPx.toFloat() / count
        val brightFrac = brightPx.toFloat() / count
        val edgeAvg = if (edgeCount > 0) edgeSum.toFloat() / edgeCount else 0f
        val avgG: Double = (gSum / count).toDouble()
        val result = IdentifyResult()
        // Heuristics — برگ پهن سبز + بافت بالا = مونسترا/فیلودندرون؛ سبز روشن یکنواخت = پوتوس؛ ...
        val candidates = listOf(
            Triple("Epipremnum aureum", "پوتوس", 78),
            Triple("Monstera deliciosa", "مونسترا", 72),
            Triple("Sansevieria trifasciata", "سانسوریا", 70),
            Triple("Chlorophytum comosum", "گندمی (عنکبوتی)", 66),
            Triple("Philodendron spp.", "فیلودندرون", 68),
            Triple("Zamioculcas zamiifolia", "زاموفیلیا", 64),
            Triple("Ficus lyrata", "فیکوس لیراتا", 60),
            Triple("Cactaceae", "کاکتوس", 58)
        )
        var pick = candidates[0]
        var bestScore = -1.0
        for ((latin, fa, base) in candidates) {
            var score = base.toDouble()
            // برگ پهن تیره (edge بالا + سبز متوسط) → مونسترا/فیلودندرون
            if ((latin.contains("Monstera") || latin.contains("Philodendron")) && edgeAvg > 30) score += 10
            if (latin.contains("Epipremnum") && greenFrac > 0.45 && edgeAvg in 8.0..30.0) score += 10
            if (latin.contains("Sansevieria") && greenFrac > 0.5 && edgeAvg < 14) score += 10
            if (latin.contains("Chlorophytum") && brightFrac > 0.3) score += 8
            if (latin.contains("Cactaceae") && greenFrac > 0.35 && brightFrac < 0.15 && avgG < 120) score += 10
            if (latin.contains("Zamioculcas") && greenFrac > 0.4 && avgG in 60.0..130.0) score += 6.0
            if (score > bestScore) { bestScore = score; pick = Triple(latin, fa, base) }
        }
        result.latin = pick.first
        result.commonName = pick.second
        result.confidence = bestScore.toInt().coerceIn(35, 92)
        return result
    }

    /** ساخت پروفایل گیاه از نتیجه تشخیص */
    fun plantFromResult(ctx: Context, result: IdentifyResult, photoPath: String, source: String): Plant {
        val entry = Catalog.findByLatin(result.latin)
        val now = System.currentTimeMillis()
        val p: Plant = if (entry != null) {
            entry.toPlant(now)
        } else {
            // گونه ناشناخته — پروفایل عمومی
            val gp = Plant()
            gp.id = now; gp.name = result.commonName.ifBlank { result.latin }.ifBlank { "گیاه ناشناخته" }
            gp.latin = result.latin
            gp.family = result.family
            gp.light = "نور روشن غیرمستقیم"
            gp.lightDetail = "برای این گیاه نور روشن غیرمستقیم مناسب است؛ نور مستقیم تند ظهر ممکن است برگ‌ها را بسوزاند."
            gp.water = "هر ۷ تا ۱۰ روز یک‌بار"
            gp.waterDetail = "وقتی سطح خاک خشک شد آبیاری کن. از ماندن آب در زیرگلدانی پرهیز کن."
            gp.humidity = "متوسط (۴۰ تا ۵۰٪)"
            gp.temp = "۱۸ تا ۲۵ درجه"
            gp.soil = "خاک گلدانی با زهکشی خوب"
            gp.fertilizer = "بهار و تابستان ماهی یک‌بار کود کامل رقیق"
            gp.pruning = "برگ‌های آسیب‌دیده را هرس کن"
            gp.toxicity = "نامشخص — دور از دسترس کودکان و حیوانات نگه دار"
            gp.tips = "این پروفایل عمومی است. اگر نام دقیق گیاه را می‌دانی، از کاتالوگ همان گونه را اضافه کن تا راهنمای دقیق‌تری بگیری."
            gp.fertSuggestion = "بهار و تابستان ماهی یک‌بار کود کامل رقیق بده."
            gp.pruneSuggestion = "برگ‌های زرد و آسیب‌دیده را از پایه بچین."
            gp.repotSuggestion = "هر ۱ تا ۲ سال یک‌بار در بهار، یک سایز بزرگ‌تر."
            gp.mistSuggestion = "گاهی مه‌پاشی ملایم خوب است."
            gp.addedAt = now
            gp.seed = (Math.random() * 100).toInt()
            gp
        }
        p.photoPath = photoPath
        p.identifySource = source
        p.confidence = result.confidence
        p.addedAt = now
        return p
    }
}
