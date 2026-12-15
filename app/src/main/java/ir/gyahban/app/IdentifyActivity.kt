package ir.gyahban.app

import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import java.io.File
import java.io.FileOutputStream

/** تحلیل عکس + تأیید/دسته‌بندی گونه + ذخیره پروفایل کامل */
class IdentifyActivity : AppCompatActivity() {

    private var photoPath: String = ""
    private var source: String = "gallery"
    private var region: String = ""
    private var result: IdentifyResult? = null
    private var apiErrorText: String = ""
    private var candidate: Plant? = null

    private lateinit var scrollBox: LinearLayout
    private lateinit var statusText: TextView
    private lateinit var bodyBox: LinearLayout
    private var analyzing = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        photoPath = intent.getStringExtra("photoPath") ?: ""
        source = intent.getStringExtra("source") ?: "gallery"
        region = intent.getStringExtra("region") ?: ""

        window.statusBarColor = C_GREEN
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(C_BG)
        }
        val top = buildTopBar()
        root.addView(top)
        val sv = ScrollView(this)
        sv.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
        )
        scrollBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        scrollBox.setPadding(dp(this@IdentifyActivity, SP_M), dp(this@IdentifyActivity, SP_M), dp(this@IdentifyActivity, SP_M), dp(this@IdentifyActivity, SP_L))
        sv.addView(scrollBox)
        root.addView(sv)
        root.layoutDirection = android.view.View.LAYOUT_DIRECTION_RTL
        setContentView(root)

        buildAnalyzingState()
        Thread { runAnalysis() }.start()
    }

    private fun buildTopBar(): LinearLayout {
        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            background = roundBg(this@IdentifyActivity, C_GREEN, 0)
            setPadding(dp(this@IdentifyActivity, SP_M), dp(this@IdentifyActivity, 14),
                dp(this@IdentifyActivity, SP_M), dp(this@IdentifyActivity, 16))
        }
        val back = TextView(this).apply {
            text = "→"
            textSize = 20f
            setTextColor(android.graphics.Color.WHITE)
            typeface = fBold(this@IdentifyActivity)
            gravity = Gravity.CENTER
            val sz = dp(this@IdentifyActivity, 42)
            layoutParams = LinearLayout.LayoutParams(sz, sz)
            background = roundBg(this@IdentifyActivity, 0x26FFFFFF, 21)
            isClickable = true
        }
        pressScale(this, back)
        back.setOnClickListener { finish() }
        bar.addView(back)
        val titleBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        titleBox.layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
            marginStart = dp(this@IdentifyActivity, 12)
        }
        val t = tvFa(this, "تشخیص گیاه از روی عکس", TS_M, android.graphics.Color.WHITE, true)
        titleBox.addView(t)
        val s = tvFa(this, "پروفایل کامل گیاه ساخته می‌شود", TS_XS, android.graphics.Color.parseColor("#BBF7D0"))
        s.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(this@IdentifyActivity, 2) }
        titleBox.addView(s)
        bar.addView(titleBox)
        return bar
    }

    private fun buildAnalyzingState() {
        scrollBox.removeAllViews()
        val card = cardView(this)
        card.setPadding(dp(this@IdentifyActivity, SP_L), dp(this@IdentifyActivity, SP_L), dp(this@IdentifyActivity, SP_L), dp(this@IdentifyActivity, SP_L))
        card.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        )
        card.gravity = Gravity.CENTER_HORIZONTAL
        // عکس
        val iv = ImageView(this)
        iv.scaleType = ImageView.ScaleType.CENTER_CROP
        val bmp = loadBitmap(photoPath, 1000)
        if (bmp != null) iv.setImageBitmap(bmp)
        iv.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(this@IdentifyActivity, 220)
        )
        iv.background = roundBg(this, C_SOFT, 16)
        iv.clipToOutline = true
        card.addView(iv)
        val pb = ProgressBar(this)
        pb.isIndeterminate = true
        pb.layoutParams = LinearLayout.LayoutParams(dp(this@IdentifyActivity, 44), dp(this@IdentifyActivity, 44)).apply {
            gravity = Gravity.CENTER_HORIZONTAL
            topMargin = dp(this@IdentifyActivity, SP_L)
        }
        card.addView(pb)
        statusText = tvFa(this, "در حال تحلیل عکس…", TS_M, C_INK, true)
        statusText.gravity = Gravity.CENTER
        statusText.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { gravity = Gravity.CENTER_HORIZONTAL; topMargin = dp(this@IdentifyActivity, SP_M) }
        card.addView(statusText)
        val sub = tvFa(this, "گونه گیاه، خانواده و شرایط نگهداری‌اش پیدا می‌شود.", TS_S, C_MUTED)
        sub.gravity = Gravity.CENTER
        sub.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { gravity = Gravity.CENTER_HORIZONTAL; topMargin = dp(this@IdentifyActivity, SP_S) }
        card.addView(sub)
        scrollBox.addView(card)
    }

    private fun runAnalysis() {
        analyzing = true
        val bmp = loadBitmap(photoPath, 1200)
        if (bmp == null) {
            runOnUiThread {
                statusText.text = "عکس خوانده نشد. برگرد و عکس دیگری انتخاب کن."
                analyzing = false
            }
            return
        }
        var res: IdentifyResult? = null
        var usedApi = false
        var apiError = ""
        val key = getSharedPreferences("gyahban_settings", MODE_PRIVATE).getString("plant_api_key", "")?.trim().orEmpty()
        if (key.isNotEmpty()) {
            runOnUiThread { if (::statusText.isInitialized) statusText.text = "در حال اتصال به سرویس تشخیص آنلاین…" }
            val b64 = Identifier.bitmapToBase64(bmp)
            res = Identifier.identifyWithApiKey(this, b64)
            usedApi = res != null
            if (!usedApi) { apiError = Identifier.lastError; android.util.Log.w("Gyahban", "Plant.id failed: ${apiError}") }
        } else {
            apiError = "بدون کلید در تنظیمات، تشخیص آنلاین انجام نشد"
        }
        if (res == null) {
            runOnUiThread { if (::statusText.isInitialized) statusText.text = "تشخیص آنلاین نشد؛ نتیجه تقریبی آفلاین ساخته می‌شود…" }
            res = Identifier.offlineGuess(bmp)
        }
        result = res
        val sourceFinal = if (usedApi) source else source + "_offline"
        val savedPath = savePhotoCopy(bmp)
        val plant = Identifier.plantFromResult(this, res!!, savedPath, sourceFinal)
        apiErrorText = apiError
        candidate = plant
        runOnUiThread {
            analyzing = false
            showResult(plant, res!!, usedApi)
        }
    }

    private fun savePhotoCopy(bmp: Bitmap): String {
        return try {
            val dir = File(filesDir, "plant_photos")
            if (!dir.exists()) dir.mkdirs()
            val f = File(dir, "plant_${System.currentTimeMillis()}.jpg")
            val out = FileOutputStream(f)
            bmp.compress(Bitmap.CompressFormat.JPEG, 85, out)
            out.close()
            f.absolutePath
        } catch (e: Exception) {
            photoPath
        }
    }

    private fun loadBitmap(path: String, maxSize: Int): Bitmap? {
        if (path.isBlank()) return null
        return try {
            val bmp = BitmapFactory.decodeFile(path) ?: return null
            val scale = maxOf(bmp.width, bmp.height).toFloat() / maxSize
            if (scale <= 1f) bmp else Bitmap.createScaledBitmap(
                bmp, (bmp.width / scale).toInt().coerceAtLeast(1),
                (bmp.height / scale).toInt().coerceAtLeast(1), true
            )
        } catch (e: Exception) {
            null
        }
    }

    private fun showResult(plant: Plant, res: IdentifyResult, usedApi: Boolean) {
        scrollBox.removeAllViews()
        // عکس بزرگ
        val hero = cardView(this)
        hero.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        )
        val iv = ImageView(this)
        iv.scaleType = ImageView.ScaleType.CENTER_CROP
        val bmp = loadBitmap(plant.photoPath, 1200) ?: loadBitmap(photoPath, 1200)
        if (bmp != null) iv.setImageBitmap(bmp)
        iv.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(this@IdentifyActivity, 240)
        )
        hero.addView(iv)
        val pad = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        pad.setPadding(dp(this@IdentifyActivity, SP_M), dp(this@IdentifyActivity, SP_M), dp(this@IdentifyActivity, SP_M), dp(this@IdentifyActivity, SP_M))
        val confBg = when {
            res.confidence >= 80 -> C_GREEN_BG
            res.confidence >= 55 -> C_AMBER_BG
            else -> C_RED_BG
        }
        val confFg = when {
            res.confidence >= 80 -> C_GREEN
            res.confidence >= 55 -> C_AMBER
            else -> C_RED
        }
        val confChip = tvFa(
            this,
            "تشخیص: ${plant.name} • اطمینان ${fmtNum(res.confidence)}٪" + if (!usedApi) " (حالت آفلاین)" else "",
            TS_XS, confFg, true
        )
        confChip.setPadding(dp(this@IdentifyActivity, 10), dp(this@IdentifyActivity, 6), dp(this@IdentifyActivity, 10), dp(this@IdentifyActivity, 6))
        confChip.background = roundBg(this, confBg, 50)
        pad.addView(confChip)
        if (!usedApi && apiErrorText.isNotBlank()) {
            val warn = tvFa(this, "آنلاین نشد: ${apiErrorText} — برای تشخیص دقیق، کلید Plant.id را در تنظیمات وارد و «تست اتصال» بگیر.", TS_XS, C_RED, true)
            warn.layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(this@IdentifyActivity, SP_S) }
            pad.addView(warn)
        }
        if (plant.latin.isNotBlank()) {
            val lat = tvFa(this, plant.latin, TS_S, C_MUTED)
            lat.layoutDirection = View.LAYOUT_DIRECTION_LTR
            lat.gravity = Gravity.START
            lat.layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(this@IdentifyActivity, SP_S) }
            pad.addView(lat)
        }
        if (plant.family.isNotBlank()) {
            val fam = tvFa(this, plant.family, TS_XS, C_GREEN, true)
            fam.setPadding(dp(this@IdentifyActivity, 10), dp(this@IdentifyActivity, 5), dp(this@IdentifyActivity, 10), dp(this@IdentifyActivity, 5))
            fam.background = roundBg(this, C_SOFT, 50)
            fam.layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(this@IdentifyActivity, SP_S) }
            pad.addView(fam)
        }
        hero.addView(pad)
        scrollBox.addView(hero)

        // نام دلخواه
        val nameCard = cardView(this)
        nameCard.setPadding(dp(this@IdentifyActivity, SP_M), dp(this@IdentifyActivity, SP_M), dp(this@IdentifyActivity, SP_M), dp(this@IdentifyActivity, SP_M))
        nameCard.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(this@IdentifyActivity, SP_M) }
        nameCard.addView(tvFa(this, "نام گیاه تو (اختیاری)", TS_S, C_MUTED, true))
        val nameInput = EditText(this).apply {
            hint = "مثلاً: پوتوس آشپزخانه"
            textSize = TS_M
            typeface = fMed(context)
            setTextColor(C_INK)
            setHintTextColor(C_FAINT)
            isSingleLine = true
            background = roundStroke(context, C_CARD, 14, C_BORDER)
            setPadding(dp(context, 14), dp(context, 12), dp(context, 14), dp(context, 12))
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        nameInput.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(this@IdentifyActivity, SP_S) }
        nameCard.addView(nameInput)
        scrollBox.addView(nameCard)

        // پیش‌نمایش شرایط نگهداری
        val guide = cardView(this)
        guide.setPadding(dp(this@IdentifyActivity, SP_M), dp(this@IdentifyActivity, SP_M), dp(this@IdentifyActivity, SP_M), dp(this@IdentifyActivity, SP_S))
        guide.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(this@IdentifyActivity, SP_M) }
        guide.addView(tvFa(this, "شرایط نگهداری این گیاه", TS_M, C_INK, true))
        val rows = listOf(
            "نور" to plant.light,
            "آبیاری" to plant.water,
            "رطوبت" to plant.humidity,
            "دما" to plant.temp,
            "خاک" to plant.soil,
            "کوددهی" to plant.fertilizer
        )
        var first = true
        for ((label, value) in rows) {
            if (value.isBlank()) continue
            if (!first) guide.addView(dividerLine())
            first = false
            val r = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            r.setPadding(0, dp(this@IdentifyActivity, 10), 0, dp(this@IdentifyActivity, 10))
            val lt = tvFa(this, label, TS_S, C_MUTED, true)
            lt.layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            r.addView(lt)
            val vt = tvFa(this, value, TS_S, C_INK)
            r.addView(vt)
            guide.addView(r)
        }
        scrollBox.addView(guide)

        // دکمه اصلی
        val saveBtn = tvFa(this, "ذخیره پروفایل گیاه", TS_M, android.graphics.Color.WHITE, true)
        saveBtn.gravity = Gravity.CENTER
        saveBtn.setPadding(dp(this@IdentifyActivity, SP_M), dp(this@IdentifyActivity, 15), dp(this@IdentifyActivity, SP_M), dp(this@IdentifyActivity, 15))
        saveBtn.background = roundBg(this, C_GREEN, 16)
        saveBtn.elevation = dp(this@IdentifyActivity, 2).toFloat()
        saveBtn.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(this@IdentifyActivity, SP_M) }
        saveBtn.isClickable = true
        pressScale(this, saveBtn)
        saveBtn.setOnClickListener {
            val custom = nameInput.text.toString().trim()
            if (custom.isNotBlank()) plant.customName = custom
            val list = Store.loadPlants(this)
            list.add(plant)
            Store.save(this, list)
            val intent = Intent().apply { putExtra("plantId", plant.id) }
            setResult(RESULT_OK, intent)
            finish()
        }
        scrollBox.addView(saveBtn)
        val pickBtn = tvFa(this, "گونه اشتباهه؟ از کاتالوگ انتخاب کن", TS_S, C_GREEN, true)
        pickBtn.gravity = Gravity.CENTER
        pickBtn.setPadding(dp(this@IdentifyActivity, SP_M), dp(this@IdentifyActivity, 14), dp(this@IdentifyActivity, SP_M), dp(this@IdentifyActivity, 14))
        pickBtn.background = roundStroke(this, C_CARD, 16, C_BORDER)
        pickBtn.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(this@IdentifyActivity, SP_S) }
        pickBtn.isClickable = true
        pressScale(this, pickBtn)
        pickBtn.setOnClickListener {
            val i = Intent(this, MainActivity::class.java).apply { putExtra("openCatalog", true); flags = Intent.FLAG_ACTIVITY_CLEAR_TOP }
            startActivity(i)
            finish()
        }
        scrollBox.addView(pickBtn)

        // گزینه‌ها
        val altRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        altRow.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(this@IdentifyActivity, SP_S) }
        val wrongBtn = tvFa(this, "گونه اشتباه است؟ از کاتالوگ انتخاب کن", TS_S, C_GREEN, true)
        wrongBtn.gravity = Gravity.CENTER
        wrongBtn.setPadding(dp(this@IdentifyActivity, SP_S), dp(this@IdentifyActivity, 12), dp(this@IdentifyActivity, SP_S), dp(this@IdentifyActivity, 12))
        wrongBtn.layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        wrongBtn.isClickable = true
        wrongBtn.setOnClickListener {
            finish()
            val i = Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra("openCatalog", true)
            }
            startActivity(i)
        }
        altRow.addView(wrongBtn)
        scrollBox.addView(altRow)

        val retryBtn = tvFa(this, "عکس دیگری بگیر", TS_S, C_MUTED, true)
        retryBtn.gravity = Gravity.CENTER
        retryBtn.setPadding(dp(this@IdentifyActivity, SP_S), dp(this@IdentifyActivity, 10), dp(this@IdentifyActivity, SP_S), dp(this@IdentifyActivity, 12))
        retryBtn.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(this@IdentifyActivity, 2) }
        retryBtn.isClickable = true
        retryBtn.setOnClickListener { finish() }
        scrollBox.addView(retryBtn)
    }

    private fun dividerLine(): View {
        val v = View(this)
        v.setBackgroundColor(android.graphics.Color.parseColor("#F1F5F9"))
        v.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(this@IdentifyActivity, 1)
        )
        return v
    }
}
