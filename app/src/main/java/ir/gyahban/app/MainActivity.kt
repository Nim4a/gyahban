package ir.gyahban.app

import android.app.AlertDialog
import android.content.Intent
import android.graphics.BitmapFactory
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    private var plants: MutableList<Plant> = mutableListOf()
    private var screen = "home"
    private var currentPlantId: Long = -1
    private var homeQuery = ""
    private var catalogQuery = ""

    private lateinit var contentBox: LinearLayout
    private lateinit var bottomBar: LinearLayout
    private lateinit var scrollView: ScrollView

    private val REQ_CAMERA = 21
    private val REQ_GALLERY = 22
    private val REQ_IDENTIFY = 23

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        plants = Store.loadPlants(this)
        // اولین اجرا: چند گیاه نمونه از کاتالوگ تا صفحه خالی/شکسته دیده نشه
        if (plants.isEmpty()) {
            plants = seedSamplePlants()
            Store.save(this, plants)
        }
        window.statusBarColor = C_GREEN

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(C_BG)
        }
        scrollView = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
            )
            isFillViewport = true
        }
        contentBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }
        scrollView.addView(contentBox)
        val divider = View(this).apply {
            setBackgroundColor(C_BORDER)
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(this@MainActivity, 1))
        }
        bottomBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setBackgroundColor(C_CARD)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }
        root.addView(scrollView)
        root.addView(divider)
        root.addView(bottomBar)
        root.layoutDirection = View.LAYOUT_DIRECTION_RTL
        setContentView(root)

        if (intent.getBooleanExtra("openCatalog", false)) screen = "catalog"
        showScreen()
    }

    /** گیاهان نمونه اولین اجرا — از کاتالوگ؛ کاربر هر کدوم رو از پروفایل حذف می‌کنه. */
    private fun seedSamplePlants(): MutableList<Plant> {
        val now = System.currentTimeMillis()
        val picks = listOf(0, 1, 2, 3, 4).mapNotNull { i -> Catalog.ALL.getOrNull(i) }
        return picks.mapIndexed { idx, e -> e.toPlant(now + idx * 1000L) }.toMutableList()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        plants = Store.loadPlants(this)
        if (intent.getBooleanExtra("openCatalog", false)) {
            screen = "catalog"
            showScreen()
        }
    }

    @Suppress("DEPRECATION")
    override fun onBackPressed() {
        if (screen == "detail") {
            screen = "home"
            showScreen()
        } else if (screen == "catalog") {
            screen = "home"
            showScreen()
        } else {
            super.onBackPressed()
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode != RESULT_OK) return
        when (requestCode) {
            REQ_CAMERA -> {
                val path = data?.getStringExtra("photoPath") ?: ""
                if (path.isNotBlank()) openIdentify(path, "camera")
            }
            REQ_GALLERY -> {
                val uri: Uri? = data?.data
                if (uri != null) {
                    val path = copyUriToCache(uri)
                    if (path != null) openIdentify(path, "gallery")
                    else toast("عکس خوانده نشد")
                }
            }
            REQ_IDENTIFY -> {
                val pid = data?.getLongExtra("plantId", -1) ?: -1
                plants = Store.loadPlants(this)
                if (pid > 0) {
                    currentPlantId = pid
                    screen = "detail"
                } else {
                    screen = "home"
                }
                showScreen()
            }
        }
    }

    private fun copyUriToCache(uri: Uri): String? {
        return try {
            val bmp = Identifier.loadUriBitmap(this, uri, 1400) ?: return null
            val f = java.io.File(cacheDir, "gallery_${System.currentTimeMillis()}.jpg")
            val out = java.io.FileOutputStream(f)
            bmp.compress(android.graphics.Bitmap.CompressFormat.JPEG, 88, out)
            out.close()
            f.absolutePath
        } catch (e: Exception) {
            null
        }
    }

    private fun openIdentify(photoPath: String, source: String) {
        val i = Intent(this, IdentifyActivity::class.java).apply {
            putExtra("photoPath", photoPath)
            putExtra("source", source)
        }
        startActivityForResult(i, REQ_IDENTIFY)
    }

    private fun toast(msg: String) {
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
    }

    private fun saveAll() {
        Store.save(this, plants)
    }

    // ---------- ناوبری ----------
    private fun showScreen() {
        contentBox.removeAllViews()
        when (screen) {
            "catalog" -> buildCatalog()
            "detail" -> buildDetail()
            "settings" -> buildSettings()
            else -> buildHome()
        }
        refreshBottomBar()
        scrollView.scrollTo(0, 0)
    }

    private fun refreshContentOnly() {
        contentBox.removeAllViews()
        when (screen) {
            "catalog" -> buildCatalog()
            "detail" -> buildDetail()
            "settings" -> buildSettings()
            else -> buildHome()
        }
        refreshBottomBar()
    }

    private fun topBar(title: String, subtitle: String, showBack: Boolean): LinearLayout {
        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = roundBg(this@MainActivity, C_GREEN, 0)
            setPadding(dp(this@MainActivity, SP_M), dp(this@MainActivity, 14),
                dp(this@MainActivity, SP_M), dp(this@MainActivity, 16))
        }
        if (showBack) {
            val back = TextView(this).apply {
                text = "→"
                textSize = 20f
                setTextColor(Color.WHITE)
                typeface = fBold(this@MainActivity)
                gravity = Gravity.CENTER
                val sz = dp(this@MainActivity, 42)
                layoutParams = LinearLayout.LayoutParams(sz, sz)
                background = roundBg(this@MainActivity, 0x26FFFFFF, 21)
                isClickable = true
            }
            pressScale(this, back)
            back.setOnClickListener {
                screen = "home"
                showScreen()
            }
            bar.addView(back)
        }
        val titles = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        titles.layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
            if (showBack) setMargins(dp(this@MainActivity, SP_M), 0, 0, 0)
        }
        val t = tvFa(this, title, TS_L, Color.WHITE, true)
        titles.addView(t)
        if (subtitle.isNotBlank()) {
            val s = tvFa(this, subtitle, TS_XS, Color.parseColor("#BBF7D0"))
            s.maxLines = 2
            s.ellipsize = android.text.TextUtils.TruncateAt.END
            s.layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(this@MainActivity, 6) }
            s.gravity = Gravity.RIGHT
            titles.addView(s)
        }
        bar.addView(titles)
        if (!showBack) {
            val pill = tvFa(this, "${fmtNum(plants.size)} گیاه", TS_XS, Color.WHITE, true)
            pill.setPadding(dp(this@MainActivity, 12), dp(this@MainActivity, 7), dp(this@MainActivity, 12), dp(this@MainActivity, 7))
            pill.background = roundBg(this, 0x33FFFFFF, 50)
            pill.layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { gravity = Gravity.CENTER_VERTICAL }
            bar.addView(pill)
        }
        return bar
    }

    private fun refreshBottomBar() {
        bottomBar.removeAllViews()
        val items: List<Pair<String, String>> = listOf(
            Pair("home", "خانه"),
            Pair("add", ""),
            Pair("catalog", "کاتالوگ"),
            Pair("settings", "تنظیمات")
        )
        for ((key, label) in items) {
            val cell = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                setPadding(0, dp(this@MainActivity, 7), 0, dp(this@MainActivity, 7))
            }
            val active = when (key) {
                "home" -> screen == "home" || screen == "detail"
                "catalog" -> screen == "catalog"
                "settings" -> screen == "settings"
                else -> false
            }
            if (key == "add") {
                val fab = TextView(this).apply {
                    text = "+"
                    textSize = 26f
                    setTextColor(Color.WHITE)
                    typeface = fBold(context)
                    gravity = Gravity.CENTER
                    val sz = dp(context, 52)
                    layoutParams = LinearLayout.LayoutParams(sz, sz)
                    background = roundBg(context, C_GREEN, 26)
                    elevation = dp(context, 3).toFloat()
                    isClickable = true
                }
                pressScale(this, fab)
                val wrap = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER_HORIZONTAL
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                    setPadding(0, dp(this@MainActivity, 2), 0, dp(this@MainActivity, 2))
                }
                wrap.addView(fab)
                fab.setOnClickListener { showAddSheet() }
                bottomBar.addView(wrap)
                continue
            }
            val iconRes = when (key) {
                "home" -> R.drawable.ic_home
                "catalog" -> R.drawable.ic_book
                else -> R.drawable.ic_settings
            }
            val iv = ImageView(this).apply {
                setImageResource(iconRes)
                setColorFilter(if (active) C_GREEN else C_FAINT)
                val sz = dp(context, 24)
                layoutParams = LinearLayout.LayoutParams(sz, sz).apply { gravity = Gravity.CENTER_HORIZONTAL }
            }
            cell.addView(iv)
            val lt = tvFa(this, label, TS_XS, if (active) C_GREEN else C_MUTED, active)
            lt.gravity = Gravity.CENTER
            lt.layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(this@MainActivity, 4); gravity = Gravity.CENTER_HORIZONTAL }
            cell.addView(lt)
            if (active) {
                val dot = View(this).apply {
                    background = roundBg(context, C_GREEN, 3)
                    val dsz = dp(context, 6)
                    layoutParams = LinearLayout.LayoutParams(dsz, dsz).apply {
                        gravity = Gravity.CENTER_HORIZONTAL
                        topMargin = dp(context, 4)
                    }
                }
                cell.addView(dot)
            }
            pressScale(this, cell)
            cell.setOnClickListener {
                screen = key
                if (key == "home") { homeQuery = "" }
                showScreen()
            }
            bottomBar.addView(cell)
        }
    }

    private fun pageBody(parent: LinearLayout): LinearLayout {
        val inner = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        inner.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { setMargins(dp(this@MainActivity, SP_M), dp(this@MainActivity, SP_M), dp(this@MainActivity, SP_M), dp(this@MainActivity, SP_L)) }
        parent.addView(inner)
        return inner
    }

    private fun fixHeaderAlignment(bar: LinearLayout) {
        bar.gravity = Gravity.CENTER_VERTICAL
    }

    // ---------- صفحه خانه ----------
    private fun buildHome() {
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        contentBox.addView(root)
        val sub = if (plants.isEmpty()) "باغچه کوچک خانگی تو" else "${fmtNum(plants.size)} گیاه داری • برای «کارهای امروز» روی هر گیاه بزن"
        root.addView(topBar("گیاهبان", sub, false))
        val body = pageBody(root)

        // جستجو
        val searchRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val sIcon = ImageView(this).apply {
            setImageResource(R.drawable.ic_search)
            setColorFilter(C_FAINT)
            val sz = dp(context, 20)
            layoutParams = LinearLayout.LayoutParams(sz, sz).apply {
                gravity = Gravity.CENTER_VERTICAL
                setMargins(0, 0, dp(context, SP_S), 0)
            }
        }
        searchRow.addView(sIcon)
        val sf = searchField("جستجو در گیاهان تو…", homeQuery)
        sf.layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        searchRow.addView(sf)
        val srlp = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        )
        searchRow.layoutParams = srlp
        body.addView(searchRow)

        // کارهای امروز — پیشنهادها (بدون رهگیری آبیاری)
        val todayTitle = tvFa(this, "پیشنهادهای نگهداری امروز", TS_L, C_INK, true)
        todayTitle.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(this@MainActivity, SP_M) }
        body.addView(todayTitle)
        val todaySub = tvFa(this, "بر اساس نوع گیاه و فصل؛ آبیاری رو خودت انجام بده، اینا پیشنهادهای کوددهی، هرس و تعویض گلدانه.", TS_S, C_MUTED)
        todaySub.setLineSpacing(0f, 1.25f)
        todaySub.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(this@MainActivity, SP_XS) }
        body.addView(todaySub)
        val todayBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        todayBox.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(this@MainActivity, SP_S) }
        body.addView(todayBox)
        fillTodaySuggestions(todayBox)

        // گیاهان من
        val secRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        secRow.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(this@MainActivity, SP_L) }
        secRow.addView(tvFa(this, "گیاهان من", TS_L, C_INK, true))
        val cnt = tvFa(this, fmtNum(plants.size), TS_XS, C_GREEN, true)
        cnt.setPadding(dp(this@MainActivity, 10), dp(this@MainActivity, 4), dp(this@MainActivity, 10), dp(this@MainActivity, 4))
        cnt.background = roundBg(this, Color.parseColor("#DCFCE7"), 50)
        cnt.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { gravity = Gravity.CENTER_VERTICAL; setMargins(dp(this@MainActivity, SP_S), 0, 0, 0) }
        secRow.addView(cnt)
        body.addView(secRow)
        val hint = tvFa(this, "روی هر کارت بزن تا راهنمای کامل و پیشنهادهای نگهداری‌اش رو ببینی.", TS_XS, C_FAINT)
        hint.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(this@MainActivity, 6) }
        body.addView(hint)

        val gridBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        gridBox.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(this@MainActivity, SP_S) }
        body.addView(gridBox)
        fillPlantGrid(gridBox, homeQuery)

        sf.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun afterTextChanged(s: Editable?) {
                homeQuery = s?.toString() ?: ""
                fillPlantGrid(gridBox, homeQuery)
            }
        })
    }

    private fun fillTodaySuggestions(box: LinearLayout) {
        box.removeAllViews()
        if (plants.isEmpty()) {
            val e = emptyCard(
                "هنوز گیاهی نداری",
                "با دکمه «افزودن گیاه» از روی عکس تشخیص بده یا از کاتالوگ انتخاب کن.",
                "افزودن اولین گیاه"
            ) { showAddSheet() }
            box.addView(e)
            return
        }
        val items = mutableListOf<Pair<Plant, String>>()
        for (p in plants) {
            suggestionsFor(p).take(1).forEach { items.add(Pair(p, it)) }
        }
        val MAX_TODAY = 12
        if (items.isEmpty()) {
            val ok = cardView(this)
            ok.setPadding(dp(this@MainActivity, SP_M), dp(this@MainActivity, SP_M), dp(this@MainActivity, SP_M), dp(this@MainActivity, SP_M))
            ok.layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(this@MainActivity, SP_S) }
            ok.addView(tvFa(this, "پیشنهاد خاصی برای امروز نیست", TS_S, C_GREEN, true))
            val s = tvFa(this, "هر گیاه را باز کن تا پیشنهادهای کوددهی، هرس و تعویض گلدانش را ببینی.", TS_S, C_MUTED)
            s.layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(this@MainActivity, SP_XS) }
            ok.addView(s)
            box.addView(ok)
            return
        }
        items.take(MAX_TODAY).forEach { (p, sug) -> box.addView(suggestionRow(p, sug)) }
        if (items.size > MAX_TODAY) {
            val more = tvFa(this, fmtNum(items.size - MAX_TODAY) + " پيشنهاد ديگري داري — روي هر گياه بزن", TS_XS, C_FAINT)
            more.layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(this@MainActivity, SP_S); gravity = Gravity.CENTER }
            box.addView(more)
        }
    }

    private fun suggestionsFor(p: Plant): List<String> {
        val out = mutableListOf<String>()
        if (p.fertSuggestion.isNotBlank()) out.add(p.fertSuggestion)
        if (p.pruneSuggestion.isNotBlank()) out.add(p.pruneSuggestion)
        if (p.repotSuggestion.isNotBlank()) out.add(p.repotSuggestion)
        if (p.mistSuggestion.isNotBlank()) out.add(p.mistSuggestion)
        return out
    }

    private fun suggestionRow(p: Plant, text: String): LinearLayout {
        val row = cardView(this)
        row.orientation = LinearLayout.HORIZONTAL
        row.setPadding(dp(this@MainActivity, 12), dp(this@MainActivity, 12), dp(this@MainActivity, 12), dp(this@MainActivity, 12))
        row.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(this@MainActivity, SP_S) }
        val badge = FrameLayout(this)
        val bsz = dp(this@MainActivity, 52)
        badge.layoutParams = LinearLayout.LayoutParams(bsz, bsz)
        badge.background = roundBg(this, C_GREEN_BG, 26)
        val leaf = LeafIconView(this, p.seed)
        leaf.layoutParams = FrameLayout.LayoutParams(bsz, bsz)
        badge.addView(leaf)
        row.addView(badge)
        val mid = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        mid.layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
            setMargins(dp(this@MainActivity, SP_M), 0, 0, 0)
        }
        val nt = tvFa(this, p.displayName(), TS_M, C_INK, true)
        nt.maxLines = 1; nt.ellipsize = android.text.TextUtils.TruncateAt.END
        nt.setSingleLine(true)
        mid.addView(nt)
        val st = tvFa(this, text, TS_S, C_MUTED)
        st.setLineSpacing(0f, 1.25f)
        st.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(this@MainActivity, 6) }
        mid.addView(st)
        row.addView(mid)
        pressScale(this, row)
        row.setOnClickListener {
            currentPlantId = p.id
            screen = "detail"
            showScreen()
        }
        return row
    }

    private fun fillPlantGrid(box: LinearLayout, query: String) {
        box.removeAllViews()
        val q = query.trim()
        val list = plants.filter {
            q.isEmpty() || it.displayName().contains(q) || it.name.contains(q) ||
                it.latin.contains(q, ignoreCase = true)
        }.sortedBy { it.displayName() }
        if (list.isEmpty()) {
            val e = emptyCard(
                if (q.isNotEmpty()) "گیاهی پیدا نشد" else "هنوز گیاهی نداری",
                if (q.isNotEmpty()) "با عبارت دیگری جستجو کن." else "از روی عکس تشخیص بده یا از کاتالوگ یک گونه انتخاب کن.",
                if (q.isNotEmpty()) null else "افزودن گیاه"
            ) { showAddSheet() }
            box.addView(e)
            return
        }
        var i = 0
        val gap = dp(this@MainActivity, SP_M)
        while (i < list.size) {
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            row.layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(this@MainActivity, SP_M) }
            val first = plantCard(list[i], i)
            first.layoutParams = (first.layoutParams as LinearLayout.LayoutParams).apply { marginEnd = gap }
            row.addView(first)
            if (i + 1 < list.size) {
                row.addView(plantCard(list[i + 1], i + 1))
            } else {
                val sp = View(this)
                sp.layoutParams = LinearLayout.LayoutParams(0, 1, 1f)
                row.addView(sp)
            }
            box.addView(row)
            i += 2
        }
    }

    private fun plantCard(p: Plant, index: Int): LinearLayout {
        val c = cardView(this)
        c.clipChildren = true
        c.layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
            setMargins(0, 0, 0, 0)
        }
        val imgBox = FrameLayout(this)
        imgBox.clipChildren = true
        imgBox.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(this@MainActivity, 132)
        )
        if (p.photoPath.isNotBlank()) {
            val bmp = loadPhoto(p.photoPath, 600)
            if (bmp != null) {
                val iv = ImageView(this).apply {
                    setImageBitmap(bmp)
                    scaleType = ImageView.ScaleType.CENTER_CROP
                    layoutParams = FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
                    )
                }
                imgBox.addView(iv)
            } else {
                imgBox.background = leafGradientBg()
                imgBox.addView(plantLeaf(p.seed + index))
            }
        } else {
            imgBox.background = leafGradientBg()
            imgBox.addView(plantLeaf(p.seed + index))
        }
        c.addView(imgBox)
        val pad = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        pad.setPadding(dp(this@MainActivity, 14), dp(this@MainActivity, 12), dp(this@MainActivity, 14), dp(this@MainActivity, 14))
        val nameT = tvFa(this, p.displayName(), TS_M, C_INK, true)
        nameT.maxLines = 1; nameT.ellipsize = android.text.TextUtils.TruncateAt.END
        pad.addView(nameT)
        if (p.latin.isNotBlank()) {
            val lat = tvLat(this, p.latin, TS_XS, C_FAINT)
            lat.maxLines = 1; lat.ellipsize = android.text.TextUtils.TruncateAt.END
            lat.layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(this@MainActivity, 6) }
            pad.addView(lat)
        }
        val waterChip = tvFa(this, p.water.takeIf { it.isNotBlank() } ?: "آبیاری طبق راهنما", TS_XS, C_GREEN2, true)
        waterChip.setPadding(dp(this@MainActivity, 11), dp(this@MainActivity, 6), dp(this@MainActivity, 11), dp(this@MainActivity, 6))
        waterChip.background = roundBg(this, C_GREEN_BG, 50)
        waterChip.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(this@MainActivity, SP_S) }
        pad.addView(waterChip)
        val added = tvFa(this, "افزوده شده: ${fmtDate(p.addedAt)}", TS_XS, C_FAINT)
        added.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(this@MainActivity, SP_XS) }
        pad.addView(added)
        c.addView(pad)
        pressScale(this, c)
        c.setOnClickListener {
            currentPlantId = p.id
            screen = "detail"
            showScreen()
        }
        return c
    }

    private fun loadPhoto(path: String, maxSize: Int): android.graphics.Bitmap? {
        return try {
            val bmp = BitmapFactory.decodeFile(path) ?: return null
            val scale = maxOf(bmp.width, bmp.height).toFloat() / maxSize
            if (scale <= 1f) bmp else android.graphics.Bitmap.createScaledBitmap(
                bmp, (bmp.width / scale).toInt().coerceAtLeast(1),
                (bmp.height / scale).toInt().coerceAtLeast(1), true
            )
        } catch (e: Exception) {
            null
        }
    }

    private fun leafGradientBg(): android.graphics.drawable.GradientDrawable {
        val g = android.graphics.drawable.GradientDrawable(
            android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(Color.parseColor("#DCFCE7"), Color.parseColor("#F0FDF4"))
        )
        g.cornerRadii = floatArrayOf(dp(this@MainActivity, 20).toFloat(), dp(this@MainActivity, 20).toFloat(), dp(this@MainActivity, 20).toFloat(), dp(this@MainActivity, 20).toFloat(), 0f, 0f, 0f, 0f)
        return g
    }

    private fun plantLeaf(seed: Int): PlantView {
        val v = PlantView(this, seed)
        v.layoutParams = FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
        )
        return v
    }

    private fun emptyCard(title: String, sub: String, btnLabel: String?, action: () -> Unit): LinearLayout {
        val e = cardView(this)
        e.gravity = Gravity.CENTER_HORIZONTAL
        e.clipChildren = true
        e.setPadding(dp(this@MainActivity, SP_L), dp(this@MainActivity, SP_L), dp(this@MainActivity, SP_L), dp(this@MainActivity, SP_L))
        e.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(this@MainActivity, SP_S) }
        val leaf = LeafIconView(this, 2)
        val lsz = dp(this@MainActivity, 72)
        leaf.layoutParams = LinearLayout.LayoutParams(lsz, lsz).apply { gravity = Gravity.CENTER_HORIZONTAL }
        e.addView(leaf)
        val t = tvFa(this, title, TS_L, C_INK, true)
        t.gravity = Gravity.CENTER
        t.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(this@MainActivity, SP_M); gravity = Gravity.CENTER_HORIZONTAL }
        e.addView(t)
        val s = tvFa(this, sub, TS_S, C_MUTED)
        s.gravity = Gravity.CENTER
        s.setLineSpacing(0f, 1.25f)
        s.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(this@MainActivity, SP_S); gravity = Gravity.CENTER_HORIZONTAL }
        e.addView(s)
        if (btnLabel != null) {
            val b = primaryButton(btnLabel)
            b.layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(this@MainActivity, SP_M); gravity = Gravity.CENTER_HORIZONTAL }
            b.setOnClickListener { action() }
            e.addView(b)
        }
        return e
    }

    private fun primaryButton(text: String): TextView {
        val b = tvFa(this, text, TS_M, Color.WHITE, true)
        b.gravity = Gravity.CENTER
        b.setPadding(dp(this@MainActivity, 18), dp(this@MainActivity, 13), dp(this@MainActivity, 18), dp(this@MainActivity, 13))
        b.background = roundBg(this, C_GREEN, 14)
        b.elevation = dp(this@MainActivity, 2).toFloat()
        b.isClickable = true
        pressScale(this, b)
        return b
    }

    private fun searchField(hint: String, initial: String): EditText {
        val e = EditText(this)
        e.hint = hint
        e.setText(initial)
        e.layoutDirection = View.LAYOUT_DIRECTION_RTL
        e.gravity = android.view.Gravity.START or android.view.Gravity.TOP
        e.textSize = TS_M
        e.setTextColor(C_INK)
        e.setHintTextColor(C_FAINT)
        e.typeface = fReg(this)
        e.background = roundStroke(this, C_CARD, 28, C_BORDER)
        e.setPadding(dp(this@MainActivity, 18), dp(this@MainActivity, 12), dp(this@MainActivity, 18), dp(this@MainActivity, 12))
        e.isSingleLine = true
        e.inputType = InputType.TYPE_CLASS_TEXT
        e.layoutDirection = View.LAYOUT_DIRECTION_RTL
        return e
    }

    // ---------- افزودن گیاه ----------
    private fun showAddSheet() {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(this@MainActivity, SP_M), dp(this@MainActivity, SP_M), dp(this@MainActivity, SP_M), dp(this@MainActivity, SP_M))
        }
        val title = tvFa(this, "افزودن گیاه جدید", TS_L, C_INK, true)
        box.addView(title)
        val sub = tvFa(this, "عکس بگیر یا از گالری انتخاب کن؛ گیاه خودکار تشخیص داده می‌شه و پروفایل کاملش ساخته می‌شه.", TS_S, C_MUTED)
        sub.setLineSpacing(0f, 1.25f)
        sub.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(this@MainActivity, SP_S) }
        box.addView(sub)

        val dialog = AlertDialog.Builder(this).setView(box).create()

        val camCard = addOptionCard(R.drawable.ic_camera, "گرفتن عکس با دوربین", "همین حالا از گیاهت عکس بگیر") {
            dialog.dismiss()
            startActivityForResult(Intent(this, CameraActivity::class.java), REQ_CAMERA)
        }
        camCard.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(this@MainActivity, SP_M) }
        box.addView(camCard)

        val galCard = addOptionCard(R.drawable.ic_image, "انتخاب از گالری", "عکس آماده گیاهت را انتخاب کن") {
            dialog.dismiss()
            val i = Intent(Intent.ACTION_PICK).apply { type = "image/*" }
            startActivityForResult(i, REQ_GALLERY)
        }
        galCard.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(this@MainActivity, SP_S) }
        box.addView(galCard)

        val catCard = addOptionCard(R.drawable.ic_book, "انتخاب از کاتالوگ", "گونه را از فهرست آماده انتخاب کن") {
            dialog.dismiss()
            screen = "catalog"
            showScreen()
        }
        catCard.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(this@MainActivity, SP_S) }
        box.addView(catCard)

        dialog.show()
    }

    private fun addOptionCard(iconRes: Int, title: String, sub: String, action: () -> Unit): LinearLayout {
        val c = cardView(this)
        c.orientation = LinearLayout.HORIZONTAL
        c.setPadding(dp(this@MainActivity, SP_M), dp(this@MainActivity, SP_M), dp(this@MainActivity, SP_M), dp(this@MainActivity, SP_M))
        c.background = roundStroke(this, C_CARD, 18, C_BORDER)
        val iconBox = FrameLayout(this)
        val isz = dp(this@MainActivity, 52)
        iconBox.layoutParams = LinearLayout.LayoutParams(isz, isz)
        iconBox.background = roundBg(this, C_GREEN_BG, 26)
        val iv = ImageView(this).apply {
            setImageResource(iconRes)
            setColorFilter(C_GREEN)
            val s = dp(context, 26)
            layoutParams = FrameLayout.LayoutParams(s, s).apply { gravity = Gravity.CENTER }
        }
        iconBox.addView(iv)
        c.addView(iconBox)
        val mid = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        mid.layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
            setMargins(dp(this@MainActivity, SP_M), 0, 0, 0)
        }
        mid.addView(tvFa(this, title, TS_M, C_INK, true))
        val st = tvFa(this, sub, TS_S, C_MUTED)
        st.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(this@MainActivity, 6) }
        mid.addView(st)
        c.addView(mid)
        val arrow = tvFa(this, "‹", TS_L, C_GREEN, true)
        arrow.gravity = Gravity.CENTER_VERTICAL
        c.addView(arrow)
        pressScale(this, c)
        c.isClickable = true
        c.setOnClickListener { action() }
        return c
    }

    // ---------- کاتالوگ ----------
    private fun buildCatalog() {
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        contentBox.addView(root)
        root.addView(topBar("کاتالوگ گیاهان", "گونه را انتخاب کن تا پروفایل کاملش ساخته شود", true))
        val body = pageBody(root)

        val searchRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val sIcon = ImageView(this).apply {
            setImageResource(R.drawable.ic_search)
            setColorFilter(C_FAINT)
            val sz = dp(context, 20)
            layoutParams = LinearLayout.LayoutParams(sz, sz).apply {
                gravity = Gravity.CENTER_VERTICAL
                setMargins(0, 0, dp(context, SP_S), 0)
            }
        }
        searchRow.addView(sIcon)
        val sf = searchField("جستجو در کاتالوگ…", catalogQuery)
        sf.layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        searchRow.addView(sf)
        body.addView(searchRow)

        val hint = tvFa(this, "روی هر گونه بزن تا به مجموعه‌ات اضافه شود.", TS_XS, C_FAINT)
        hint.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(this@MainActivity, SP_S) }
        body.addView(hint)

        val listBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        listBox.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(this@MainActivity, SP_M) }
        body.addView(listBox)
        fillCatalog(listBox, catalogQuery)

        sf.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun afterTextChanged(s: Editable?) {
                catalogQuery = s?.toString() ?: ""
                fillCatalog(listBox, catalogQuery)
            }
        })
    }

    private fun fillCatalog(box: LinearLayout, query: String) {
        box.removeAllViews()
        val list = Catalog.search(query)
        if (list.isEmpty()) {
            box.addView(tvFa(this, "گونه‌ای با این نام در کاتالوگ نیست.", TS_S, C_MUTED))
            return
        }
        for (e in list) box.addView(catalogRow(e))
    }

    private fun difficultyChip(d: String): Pair<Int, Int> {
        return when (d) {
            "سخت" -> Pair(C_RED_BG, C_RED)
            "متوسط" -> Pair(C_AMBER_BG, C_AMBER)
            else -> Pair(C_GREEN_BG, C_GREEN2)
        }
    }

    private fun catalogRow(e: Catalog.Entry): LinearLayout {
        val row = cardView(this)
        row.orientation = LinearLayout.HORIZONTAL
        row.setPadding(dp(this@MainActivity, 12), dp(this@MainActivity, 12), dp(this@MainActivity, 12), dp(this@MainActivity, 12))
        row.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { bottomMargin = dp(this@MainActivity, SP_S) }
        val thumb = FrameLayout(this)
        val tsz = dp(this@MainActivity, 64)
        thumb.layoutParams = LinearLayout.LayoutParams(tsz, tsz)
        thumb.background = roundBg(this, C_GREEN_BG, 16)
        thumb.addView(LeafIconView(this, e.seed).apply {
            layoutParams = FrameLayout.LayoutParams(tsz, tsz)
        })
        row.addView(thumb)
        val mid = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        mid.layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
            setMargins(dp(this@MainActivity, SP_M), 0, 0, 0)
        }
        val nt = tvFa(this, e.name, TS_M, C_INK, true)
        nt.maxLines = 1; nt.ellipsize = android.text.TextUtils.TruncateAt.END
        mid.addView(nt)
        val lat = tvLat(this, e.latin, TS_XS, C_FAINT)
        lat.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(this@MainActivity, 6) }
        mid.addView(lat)
        val meta = tvFa(this, "${e.light} • ${e.water}", TS_XS, C_MUTED)
        meta.maxLines = 1; meta.ellipsize = android.text.TextUtils.TruncateAt.END
        meta.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(this@MainActivity, 6) }
        mid.addView(meta)
        row.addView(mid)
        val (dbg, dfg) = difficultyChip(e.difficulty)
        val chipT = tvFa(this, e.difficulty, TS_XS, dfg, true)
        chipT.setPadding(dp(this@MainActivity, 12), dp(this@MainActivity, 6), dp(this@MainActivity, 12), dp(this@MainActivity, 6))
        chipT.background = roundBg(this, dbg, 50)
        chipT.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { gravity = Gravity.CENTER_VERTICAL; setMargins(dp(this@MainActivity, SP_S), 0, 0, 0) }
        row.addView(chipT)
        pressScale(this, row)
        row.setOnClickListener {
            val now = System.currentTimeMillis()
            val p = e.toPlant(now + (Math.random() * 1000).toInt())
            p.addedAt = now
            plants.add(p)
            saveAll()
            toast("«${p.displayName()}» اضافه شد")
            currentPlantId = p.id
            screen = "detail"
            showScreen()
        }
        return row
    }

    // ---------- جزئیات ----------
    private fun findPlant(id: Long): Plant? = plants.firstOrNull { it.id == id }

    private fun buildDetail() {
        val p = findPlant(currentPlantId)
        if (p == null) {
            screen = "home"
            buildHome()
            return
        }
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        contentBox.addView(root)
        root.addView(topBar("جزئیات گیاه", if (p.latin.isNotBlank()) p.latin else "", true))
        val body = pageBody(root)

        // هیرو عکس
        val hero = cardView(this)
        hero.clipChildren = true
        hero.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        )
        val imgBox = FrameLayout(this)
        imgBox.clipChildren = true
        imgBox.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(this@MainActivity, 260)
        )
        var hasPhoto = false
        if (p.photoPath.isNotBlank()) {
            val bmp = loadPhoto(p.photoPath, 1200)
            if (bmp != null) {
                val iv = ImageView(this).apply {
                    setImageBitmap(bmp)
                    scaleType = ImageView.ScaleType.CENTER_CROP
                    layoutParams = FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
                    )
                }
                imgBox.addView(iv)
                hasPhoto = true
            }
        }
        if (!hasPhoto) {
            imgBox.background = leafGradientBg()
            imgBox.addView(plantLeaf(p.seed))
        }
        hero.addView(imgBox)
        if (p.confidence > 0) {
            val conf = tvFa(this, "اطمینان تشخیص: ${fmtNum(p.confidence)}٪", TS_XS, Color.WHITE, true)
            conf.setPadding(dp(this@MainActivity, 10), dp(this@MainActivity, 6), dp(this@MainActivity, 10), dp(this@MainActivity, 6))
            conf.background = roundBg(this, 0xCC15803D.toInt(), 50)
            val clp = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
            )
            clp.gravity = Gravity.BOTTOM or Gravity.START
            clp.setMargins(dp(this@MainActivity, 12), 0, 0, dp(this@MainActivity, 12))
            conf.layoutParams = clp
            imgBox.addView(conf)
        }
        body.addView(hero)

        // نام + اسم علمی زیرش + جستجوی گوگل + ویرایش نام
        val nameCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        nameCol.addView(tvFa(this, p.displayName(), TS_XL, C_INK, true))
        if (p.latin.isNotBlank()) {
            val sci = tvLat(this, p.latin, TS_XS, C_MUTED)
            sci.maxLines = 2
            sci.layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(this@MainActivity, 6) }
            nameCol.addView(sci)
        }
        val nameRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        nameRow.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(this@MainActivity, SP_M) }
        nameRow.addView(nameCol)
        // جستجوی نام گیاه در گوگل
        val searchName = tvFa(this, "جستجو", TS_S, C_GREEN2, true)
        searchName.setPadding(dp(this@MainActivity, 14), dp(this@MainActivity, 11), dp(this@MainActivity, 14), dp(this@MainActivity, 11))
        searchName.background = roundStroke(this, C_CARD, 12, C_GREEN2)
        searchName.isClickable = true
        pressScale(this, searchName)
        searchName.setOnClickListener {
            val q = java.net.URLEncoder.encode(p.displayName(), "utf-8")
            try {
                startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://www.google.com/search?q=$q")))
            } catch (ex: Exception) {
                Toast.makeText(this, "مرورگر باز نشد", Toast.LENGTH_SHORT).show()
            }
        }
        searchName.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { setMargins(dp(this@MainActivity, SP_M), 0, 0, 0); gravity = Gravity.CENTER_VERTICAL }
        nameRow.addView(searchName)
        val editName = tvFa(this, "ویرایش نام", TS_S, C_GREEN, true)
        editName.setPadding(dp(this@MainActivity, 14), dp(this@MainActivity, 11), dp(this@MainActivity, 14), dp(this@MainActivity, 11))
        editName.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { setMargins(dp(this@MainActivity, SP_M), 0, 0, 0); gravity = Gravity.CENTER_VERTICAL }
        editName.isClickable = true
        pressScale(this, editName)
        editName.setOnClickListener { showFieldDialog(p, "نام گیاه تو", "customName") }
        nameRow.addView(editName)
        body.addView(nameRow)

        if (p.latin.isNotBlank() || p.family.isNotBlank()) {
            val metaRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            metaRow.layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(this@MainActivity, SP_S) }
            if (p.family.isNotBlank()) {
                val fam = tvFa(this, p.family, TS_XS, C_GREEN2, true)
                fam.setPadding(dp(this@MainActivity, 12), dp(this@MainActivity, 6), dp(this@MainActivity, 12), dp(this@MainActivity, 6))
                fam.background = roundBg(this, C_SOFT, 50)
                metaRow.addView(fam)
            }
            if (p.identifySource.isNotBlank()) {
                val srcLabel = when {
                    p.identifySource.contains("camera") -> "تشخیص از دوربین"
                    p.identifySource.contains("gallery") -> "تشخیص از گالری"
                    p.identifySource == "catalog" -> "از کاتالوگ"
                    else -> "دستی"
                }
                val src = tvFa(this, srcLabel, TS_XS, C_MUTED, true)
                src.setPadding(dp(this@MainActivity, 10), dp(this@MainActivity, 5), dp(this@MainActivity, 10), dp(this@MainActivity, 5))
                src.background = roundBg(this, C_SOFT, 50)
                src.layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { if (p.family.isNotBlank()) setMargins(dp(this@MainActivity, SP_S), 0, 0, 0) }
                metaRow.addView(src)
            }
            body.addView(metaRow)
        }

        // کارت‌های اطلاعات سریع
        val quickTitle = tvFa(this, "شرایط نگهداری", TS_L, C_INK, true)
        quickTitle.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(this@MainActivity, SP_L) }
        body.addView(quickTitle)
        body.addView(quickRow(R.drawable.ic_sun, p.light, "نور", p.lightDetail))
        body.addView(quickRow(R.drawable.ic_drop, p.water, "آبیاری", p.waterDetail))
        body.addView(quickRow(R.drawable.ic_wind, p.humidity, "رطوبت", ""))
        body.addView(quickRow(R.drawable.ic_thermo, p.temp, "دما", ""))

        // پیشنهادهای نگهداری
        body.addView(suggestionsCard(p))

        // راهنمای کامل
        body.addView(guideCard(p))

        // گیاه شما
        body.addView(yourPlantCard(p))

        // حذف
        val del = tvFa(this, "حذف این گیاه", TS_M, C_RED, true)
        del.gravity = Gravity.CENTER
        del.setPadding(dp(this@MainActivity, SP_M), dp(this@MainActivity, 15), dp(this@MainActivity, SP_M), dp(this@MainActivity, 15))
        del.background = roundStroke(this, C_RED_BG, 16, Color.parseColor("#FECACA"))
        del.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(this@MainActivity, SP_L) }
        del.isClickable = true
        pressScale(this, del)
        del.setOnClickListener { showDeleteDialog(p) }
        body.addView(del)
    }

    private fun quickRow(iconRes: Int, value: String, label: String, detail: String): LinearLayout {
        val c = cardView(this)
        c.orientation = LinearLayout.HORIZONTAL
        c.setPadding(dp(this@MainActivity, SP_M), dp(this@MainActivity, SP_M), dp(this@MainActivity, SP_M), dp(this@MainActivity, SP_M))
        c.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(this@MainActivity, SP_S) }
        val iconBox = FrameLayout(this)
        val isz = dp(this@MainActivity, 46)
        iconBox.layoutParams = LinearLayout.LayoutParams(isz, isz)
        iconBox.background = roundBg(this, C_SOFT, 23)
        val iv = ImageView(this).apply {
            setImageResource(iconRes)
            setColorFilter(C_GREEN)
            val s = dp(context, 24)
            layoutParams = FrameLayout.LayoutParams(s, s).apply { gravity = Gravity.CENTER }
        }
        iconBox.addView(iv)
        c.addView(iconBox)
        val mid = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        mid.layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
            setMargins(dp(this@MainActivity, SP_M), 0, 0, 0)
        }
        mid.addView(tvFa(this, label, TS_XS, C_FAINT, true))
        val vt = tvFa(this, value.ifBlank { "—" }, TS_S, C_INK)
        vt.setLineSpacing(0f, 1.2f)
        vt.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(this@MainActivity, 6) }
        mid.addView(vt)
        if (detail.isNotBlank()) {
            val dt = tvFa(this, detail, TS_S, C_MUTED)
            dt.setLineSpacing(0f, 1.25f)
            dt.layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(this@MainActivity, 6) }
            mid.addView(dt)
        }
        c.addView(mid)
        return c
    }

    private fun suggestionsCard(p: Plant): LinearLayout {
        val c = cardView(this)
        c.setPadding(dp(this@MainActivity, SP_M), dp(this@MainActivity, SP_M), dp(this@MainActivity, SP_M), dp(this@MainActivity, SP_XS))
        c.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(this@MainActivity, SP_M) }
        c.addView(tvFa(this, "پیشنهادهای نگهداری", TS_L, C_INK, true))
        val sub = tvFa(this, "کوددهی، هرس و کارهای دوره‌ای این گیاه", TS_S, C_MUTED)
        sub.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(this@MainActivity, 6) }
        c.addView(sub)
        val items = listOf(
            Triple(R.drawable.ic_fertilizer, "کوددهی", p.fertSuggestion),
            Triple(R.drawable.ic_scissors, "هرس", p.pruneSuggestion),
            Triple(R.drawable.ic_pot, "تعویض گلدان", p.repotSuggestion),
            Triple(R.drawable.ic_spray, "مه‌پاشی و رطوبت", p.mistSuggestion)
        )
        var first = true
        for ((iconRes, label, text) in items) {
            if (text.isBlank()) continue
            if (!first) c.addView(dividerLine())
            first = false
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            row.setPadding(0, dp(this@MainActivity, 14), 0, dp(this@MainActivity, 14))
            val iconBox = FrameLayout(this)
            val isz = dp(this@MainActivity, 42)
            iconBox.layoutParams = LinearLayout.LayoutParams(isz, isz)
            iconBox.background = roundBg(this, C_AMBER_BG, 21)
            val iv = ImageView(this).apply {
                setImageResource(iconRes)
                setColorFilter(C_AMBER)
                val s = dp(context, 22)
                layoutParams = FrameLayout.LayoutParams(s, s).apply { gravity = Gravity.CENTER }
            }
            iconBox.addView(iv)
            row.addView(iconBox)
            val mid = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            mid.layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                setMargins(dp(this@MainActivity, SP_M), 0, 0, 0)
            }
            mid.addView(tvFa(this, label, TS_S, C_INK, true))
            val bt = tvFa(this, text, TS_S, C_MUTED)
            bt.setLineSpacing(0f, 1.3f)
            bt.layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(this@MainActivity, 6) }
            mid.addView(bt)
            row.addView(mid)
            c.addView(row)
        }
        val bp = View(this)
        bp.layoutParams = LinearLayout.LayoutParams(1, dp(this@MainActivity, SP_XS))
        c.addView(bp)
        return c
    }

    private fun guideCard(p: Plant): LinearLayout {
        val c = cardView(this)
        c.setPadding(dp(this@MainActivity, SP_M), dp(this@MainActivity, SP_M), dp(this@MainActivity, SP_M), dp(this@MainActivity, SP_XS))
        c.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(this@MainActivity, SP_M) }
        c.addView(tvFa(this, "راهنمای کامل نگهداری", TS_L, C_INK, true))
        val rows = listOf(
            "نور" to p.lightDetail.ifBlank { p.light },
            "آبیاری" to p.waterDetail.ifBlank { p.water },
            "رطوبت" to p.humidity,
            "دما" to p.temp,
            "خاک" to p.soil,
            "کوددهی" to p.fertilizer,
            "هرس" to p.pruning,
            "سمیت" to p.toxicity,
            "نکته‌های مهم" to p.tips
        )
        var first = true
        for ((label, bodyTxt) in rows) {
            if (bodyTxt.isBlank()) continue
            if (!first) c.addView(dividerLine())
            first = false
            val isTox = label == "سمیت"
            val isSafe = bodyTxt.contains("غیرسمی") || bodyTxt.contains("بی‌خطر")
            val lt = tvFa(
                this,
                if (isTox) (if (isSafe) "سمیت — بی‌خطر" else "سمیت") else label,
                TS_S,
                if (isTox) (if (isSafe) C_GREEN2 else C_RED) else C_GREEN2,
                true
            )
            val isFirstRow = first
            lt.layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { if (!isFirstRow) topMargin = dp(this@MainActivity, SP_S) }
            c.addView(lt)
            val bt = tvFa(this, bodyTxt, TS_S, Color.parseColor("#334155"))
            bt.setLineSpacing(0f, 1.35f)
            bt.layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(this@MainActivity, SP_XS) }
            c.addView(bt)
        }
        val bp = View(this)
        bp.layoutParams = LinearLayout.LayoutParams(1, dp(this@MainActivity, SP_S))
        c.addView(bp)
        return c
    }

    private fun yourPlantCard(p: Plant): LinearLayout {
        val c = cardView(this)
        c.setPadding(dp(this@MainActivity, SP_M), dp(this@MainActivity, SP_M), dp(this@MainActivity, SP_M), dp(this@MainActivity, SP_XS))
        c.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(this@MainActivity, SP_M) }
        c.addView(tvFa(this, "گیاه شما", TS_L, C_INK, true))
        c.addView(infoRow("تاریخ افزودن", fmtDate(p.addedAt)))
        c.addView(dividerLine())
        c.addView(editableRow(p, "اتاق / مکان", p.room.ifBlank { "ثبت نشده" }, "room"))
        c.addView(dividerLine())
        c.addView(editableRow(p, "یادداشت شما", p.notes.ifBlank { "—" }, "notes"))
        val bp = View(this)
        bp.layoutParams = LinearLayout.LayoutParams(1, dp(this@MainActivity, SP_XS))
        c.addView(bp)
        return c
    }

    private fun infoRow(label: String, value: String): LinearLayout {
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        row.setPadding(0, dp(this@MainActivity, 14), 0, dp(this@MainActivity, 14))
        val lt = tvFa(this, label, TS_S, C_MUTED, true)
        lt.layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        row.addView(lt)
        val vt = tvFa(this, value, TS_S, C_INK)
        vt.gravity = Gravity.END
        vt.layoutParams = LinearLayout.LayoutParams(
            0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
        ).apply { setMargins(dp(this@MainActivity, SP_S), 0, 0, 0) }
        row.addView(vt)
        return row
    }

    private fun editableRow(p: Plant, label: String, value: String, field: String): LinearLayout {
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        row.setPadding(0, dp(this@MainActivity, 14), 0, dp(this@MainActivity, 14))
        val lt = tvFa(this, label, TS_S, C_MUTED, true)
        lt.layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        row.addView(lt)
        val vt = tvFa(this, value, TS_S, C_INK)
        vt.gravity = Gravity.END
        vt.layoutParams = LinearLayout.LayoutParams(
            0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
        ).apply { setMargins(dp(this@MainActivity, SP_S), 0, 0, 0) }
        row.addView(vt)
        val edit = tvFa(this, "ویرایش", TS_S, C_GREEN, true)
        edit.setPadding(dp(this@MainActivity, 12), dp(this@MainActivity, 8), dp(this@MainActivity, 12), dp(this@MainActivity, 8))
        edit.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { setMargins(dp(this@MainActivity, SP_S), 0, 0, 0) }
        edit.isClickable = true
        pressScale(this, edit)
        edit.setOnClickListener { showFieldDialog(p, label, field) }
        row.addView(edit)
        return row
    }

    private fun dividerLine(): View {
        val v = View(this)
        v.setBackgroundColor(Color.parseColor("#F1F5F9"))
        v.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(this@MainActivity, 1)
        ).apply { topMargin = dp(this@MainActivity, SP_S); bottomMargin = dp(this@MainActivity, SP_S) }
        return v
    }

    private fun showFieldDialog(p: Plant, label: String, field: String) {
        val initial = when (field) {
            "room" -> p.room
            "notes" -> p.notes
            "customName" -> p.customName
            else -> ""
        }
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(this@MainActivity, SP_M), dp(this@MainActivity, SP_S), dp(this@MainActivity, SP_M), dp(this@MainActivity, 4))
        }
        val input = EditText(this).apply {
            hint = label
            setText(initial)
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            textSize = TS_M
            typeface = fMed(context)
            setTextColor(C_INK)
            setHintTextColor(C_FAINT)
            background = roundStroke(context, C_CARD, 14, C_BORDER)
            setPadding(dp(context, 14), dp(context, 12), dp(context, 14), dp(context, 12))
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            if (field == "notes") {
                inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
                minLines = 3
                gravity = Gravity.TOP or Gravity.START
            } else {
                isSingleLine = true
            }
        }
        box.addView(input)
        AlertDialog.Builder(this)
            .setTitle(label)
            .setView(box)
            .setPositiveButton("ذخیره") { _, _ ->
                val v = input.text.toString().trim()
                when (field) {
                    "room" -> p.room = v
                    "notes" -> p.notes = v
                    "customName" -> p.customName = v
                }
                saveAll()
                refreshContentOnly()
            }
            .setNegativeButton("انصراف", null)
            .show()
    }

    private fun showDeleteDialog(p: Plant) {
        AlertDialog.Builder(this)
            .setTitle("حذف گیاه")
            .setMessage("«${p.displayName()}» برای همیشه حذف شود؟")
            .setPositiveButton("حذف") { _, _ ->
                plants.removeAll { it.id == p.id }
                saveAll()
                toast("گیاه حذف شد")
                screen = "home"
                showScreen()
            }
            .setNegativeButton("انصراف", null)
            .show()
    }

    // ---------- تنظیمات ----------
    private fun buildSettings() {
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        contentBox.addView(root)
        root.addView(topBar("تنظیمات", "کلید تشخیص آنلاین و اطلاعات اپ", true))
        val body = pageBody(root)

        val apiCard = cardView(this)
        apiCard.setPadding(dp(this@MainActivity, SP_M), dp(this@MainActivity, SP_M), dp(this@MainActivity, SP_M), dp(this@MainActivity, SP_M))
        apiCard.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        )
        apiCard.addView(tvFa(this, "کلید تشخیص گیاه (Plant.id)", TS_M, C_INK, true))
        val desc = tvFa(
            this,
            "اگر کلید API داری اینجا وارد کن تا تشخیص عکس دقیق و آنلاین انجام شود. بدون کلید، اپ با حدس آفلاین کار می‌کند و اطمینان پایین‌تری نشان می‌دهد. برای تشخیص دقیق و آنلاین: ۱) روی «گرفتن کلید رایگان» بزن و در پنل Kindwise با ایمیل حساب بساز. ۲) از بخش API یک کلید بساز و کپی کن. ۳) همینجا بچسبون و «ذخیره کلید» بزن. کلید فقط روی این گوشی می‌مونه و برای کسی فرستاده نمی‌شه.",
            TS_S, C_MUTED
        )
        desc.setLineSpacing(0f, 1.3f)
        desc.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(this@MainActivity, SP_S) }
        apiCard.addView(desc)
        val prefs = getSharedPreferences("gyahban_settings", MODE_PRIVATE)
        val savedKey = prefs.getString("plant_api_key", "") ?: ""
        val keyInput = EditText(this).apply {
            hint = "کلید API"
            setText(savedKey)
            textSize = TS_S
            typeface = fMed(context)
            setTextColor(C_INK)
            setHintTextColor(C_FAINT)
            isSingleLine = true
            background = roundStroke(context, C_CARD, 14, C_BORDER)
            setPadding(dp(context, 14), dp(context, 12), dp(context, 14), dp(context, 12))
            layoutDirection = View.LAYOUT_DIRECTION_LTR
        }
        keyInput.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(this@MainActivity, SP_M) }
        apiCard.addView(keyInput)
        val saveKey = primaryButton("ذخیره کلید")
        saveKey.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(this@MainActivity, SP_M) }
        saveKey.setOnClickListener {
            prefs.edit().putString("plant_api_key", keyInput.text.toString().trim()).apply()
            toast("کلید ذخیره شد")
        }
        apiCard.addView(saveKey)
        val testKey = tvFa(this, "تست اتصال و اعتبار کلید", TS_S, C_GREEN, true)
        testKey.gravity = Gravity.CENTER
        testKey.setPadding(dp(this@MainActivity, SP_M), dp(this@MainActivity, 12), dp(this@MainActivity, SP_M), dp(this@MainActivity, 12))
        testKey.background = roundStroke(this, C_CARD, 14, C_BORDER)
        testKey.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(this@MainActivity, SP_S) }
        testKey.isClickable = true
        pressScale(this, testKey)
        testKey.setOnClickListener {
            testKey.text = "در حال تست…"
            val k = keyInput.text.toString()
            Thread {
                val msg = Identifier.testKey(this, k)
                runOnUiThread {
                    testKey.text = "تست اتصال و اعتبار کلید"
                    Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
                    android.util.Log.w("Gyahban", "testKey: ")
                }
            }.start()
        }
        apiCard.addView(testKey)
        val getKeyBtn = tvFa(this, "گرفتن کلید رایگان (Kindwise)", TS_S, Color.WHITE, true)
        getKeyBtn.gravity = Gravity.CENTER
        getKeyBtn.setPadding(dp(this@MainActivity, SP_M), dp(this@MainActivity, 12), dp(this@MainActivity, SP_M), dp(this@MainActivity, 12))
        getKeyBtn.background = roundBg(this, C_GREEN, 14)
        getKeyBtn.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(this@MainActivity, SP_S) }
        getKeyBtn.isClickable = true
        pressScale(this, getKeyBtn)
        getKeyBtn.setOnClickListener {
            try {
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://admin.kindwise.com/signup?source=gyahban")))
            } catch (e: Exception) {
                Toast.makeText(this, "مرورگر باز نشد؛ kindwise.com را دستی باز کن", Toast.LENGTH_LONG).show()
            }
        }
        apiCard.addView(getKeyBtn)
        val keyStatus = tvFa(this, if (savedKey.isBlank()) "وضعیت: بدون کلید — تشخیص فعلاً آفلاین است" else "وضعیت: کلید ذخیره شده — تشخیص آنلاین فعال است", TS_XS, if (savedKey.isBlank()) C_RED else C_GREEN2, true)
        keyStatus.gravity = Gravity.CENTER
        keyStatus.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(this@MainActivity, SP_S) }
        apiCard.addView(keyStatus)
        body.addView(apiCard)

        val aboutCard = cardView(this)
        aboutCard.setPadding(dp(this@MainActivity, SP_M), dp(this@MainActivity, SP_M), dp(this@MainActivity, SP_M), dp(this@MainActivity, SP_XS))
        aboutCard.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(this@MainActivity, SP_M) }
        aboutCard.addView(tvFa(this, "درباره گیاهبان", TS_M, C_INK, true))
        val aboutTexts = listOf(
            "نسخه" to "۳.۰",
            "تعداد گیاه‌ها" to fmtNum(plants.size),
            "ذخیره‌سازی" to "فقط روی همین گوشی"
        )
        var first = true
        for ((label, value) in aboutTexts) {
            if (!first) aboutCard.addView(dividerLine())
            first = false
            aboutCard.addView(infoRow(label, value))
        }
        val bp = View(this)
        bp.layoutParams = LinearLayout.LayoutParams(1, dp(this@MainActivity, SP_XS))
        aboutCard.addView(bp)
        body.addView(aboutCard)
    }
}
