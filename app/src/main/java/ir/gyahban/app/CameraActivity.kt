package ir.gyahban.app

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import java.io.File

/** دوربین داخل اپ — عکس می‌گیره و برمی‌گرده به IdentifyActivity */
class CameraActivity : AppCompatActivity() {

    private var imageCapture: ImageCapture? = null
    private lateinit var previewView: PreviewView
    private var flashOn = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = FrameLayout(this)
        previewView = PreviewView(this).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
        root.addView(previewView, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
        ))

        // قاب راهنما
        val guide = View(this)
        guide.background = roundStroke(this, 0x00000000, 0, 0x66FFFFFF.toInt())
        val gw = dp(this@CameraActivity, 240); val gh = dp(this@CameraActivity, 300)
        val glp = FrameLayout.LayoutParams(gw, gh)
        glp.gravity = Gravity.CENTER
        guide.layoutParams = glp
        root.addView(guide)
        val hint = tvFa(this, "گیاه را وسط قاب بگذار", TS_S, android.graphics.Color.WHITE, true)
        hint.gravity = Gravity.CENTER
        hint.setPadding(dp(this@CameraActivity, 14), dp(this@CameraActivity, 8), dp(this@CameraActivity, 14), dp(this@CameraActivity, 8))
        hint.background = roundBg(this, 0x99000000.toInt(), 50)
        val hlp = FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
        )
        hlp.gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
        hlp.setMargins(0, 0, 0, dp(this@CameraActivity, 150))
        hint.layoutParams = hlp
        root.addView(hint)

        // دکمه‌های پایین
        val bottom = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(0, dp(this@CameraActivity, 16), 0, dp(this@CameraActivity, 20))
        }
        val blp = FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        )
        blp.gravity = Gravity.BOTTOM
        bottom.layoutParams = blp
        bottom.background = roundBg(this, 0xCC000000.toInt(), 0)

        val flashBtn = camBtn("فلش") {
            flashOn = !flashOn
            imageCapture?.flashMode = if (flashOn) ImageCapture.FLASH_MODE_ON else ImageCapture.FLASH_MODE_OFF
            toast2(if (flashOn) "فلش روشن" else "فلش خاموش")
        }
        val shutter = TextView(this).apply {
            text = ""
            val sz = dp(this@CameraActivity, 72)
            layoutParams = LinearLayout.LayoutParams(sz, sz)
            background = roundStroke(this@CameraActivity, 0xFFFFFFFF.toInt(), 36, C_GREEN)
            isClickable = true
        }
        pressScale(this, shutter)
        shutter.setOnClickListener { takePhoto() }
        val closeBtn = camBtn("بستن") { finish() }
        val lp1 = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        val lp2 = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { marginStart = dp(this@CameraActivity, 18); marginEnd = dp(this@CameraActivity, 18) }
        val lp3 = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        bottom.addView(flashBtn.apply { layoutParams = lp1 })
        bottom.addView(shutter)
        bottom.addView(closeBtn.apply { layoutParams = lp3 })
        root.addView(bottom)
        root.layoutDirection = android.view.View.LAYOUT_DIRECTION_RTL
        setContentView(root)

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
            != PackageManager.PERMISSION_GRANTED
        ) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.CAMERA), 11)
        } else {
            startCamera()
        }
    }

    private fun camBtn(label: String, action: () -> Unit): TextView {
        val b = tvFa(this, label, TS_S, android.graphics.Color.WHITE, true)
        b.gravity = Gravity.CENTER
        b.setPadding(dp(this@CameraActivity, 14), dp(this@CameraActivity, 10), dp(this@CameraActivity, 14), dp(this@CameraActivity, 10))
        b.isClickable = true
        pressScale(this, b)
        b.setOnClickListener { action() }
        return b
    }

    private fun toast2(msg: String) {
        android.widget.Toast.makeText(this, msg, android.widget.Toast.LENGTH_SHORT).show()
    }

    override fun onRequestPermissionsResult(req: Int, perms: Array<String>, results: IntArray) {
        super.onRequestPermissionsResult(req, perms, results)
        if (req == 11 && results.isNotEmpty() && results[0] == PackageManager.PERMISSION_GRANTED) {
            startCamera()
        } else {
            toast2("برای استفاده از دوربین مجوز لازم است")
            finish()
        }
    }

    private fun startCamera() {
        val providerFuture = ProcessCameraProvider.getInstance(this)
        providerFuture.addListener({
            val provider = providerFuture.get()
            val preview = Preview.Builder().build().also {
                it.setSurfaceProvider(previewView.surfaceProvider)
            }
            imageCapture = ImageCapture.Builder()
                .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                .build()
            try {
                provider.unbindAll()
                provider.bindToLifecycle(this, CameraSelector.DEFAULT_BACK_CAMERA, preview, imageCapture)
            } catch (e: Exception) {
                toast2("دوربین در دسترس نیست")
                finish()
            }
        }, ContextCompat.getMainExecutor(this))
    }

    private fun takePhoto() {
        val capture = imageCapture ?: return
        val file = File(cacheDir, "capture_${System.currentTimeMillis()}.jpg")
        val opts = ImageCapture.OutputFileOptions.Builder(file).build()
        capture.takePicture(opts, ContextCompat.getMainExecutor(this),
            object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(output: ImageCapture.OutputFileResults) {
                    val intent = android.content.Intent().apply {
                        putExtra("photoPath", file.absolutePath)
                    }
                    setResult(RESULT_OK, intent)
                    finish()
                }
                override fun onError(exception: ImageCaptureException) {
                    toast2("عکس گرفته نشد: ${exception.message}")
                }
            })
    }
}
