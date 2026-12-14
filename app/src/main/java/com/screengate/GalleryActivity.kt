package com.screengate

import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.GridLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import java.util.concurrent.Executors

/**
 * 圖片庫：加入 / 刪除圖片。
 * 帶 extra "pick"=true 開啟時是挑選模式，回傳 "selected"（空 = 使用整個圖片庫）。
 */
class GalleryActivity : AppCompatActivity() {
    private var pickMode = false
    private val selected = linkedSetOf<String>()
    private lateinit var grid: GridLayout
    private lateinit var info: TextView
    private val pool = Executors.newFixedThreadPool(2)

    private val picker = registerForActivityResult(ActivityResultContracts.GetMultipleContents()) { uris ->
        if (uris.isNotEmpty()) importUris(uris)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        pickMode = intent.getBooleanExtra("pick", false)
        intent.getStringArrayListExtra("selected")?.let { selected.addAll(it) }
        title = if (pickMode) "挑選圖片" else "圖片庫"

        val body = vbox(12)
        val bar = hbox()
        bar.add(button("＋ 加入圖片") { picker.launch("image/*") }, 0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        if (!pickMode) {
            bar.add(button("還原範例圖") {
                val n = Store.restoreSamples(this)
                Toast.makeText(this, if (n > 0) "補回 $n 張範例圖" else "範例圖都在", Toast.LENGTH_SHORT).show()
                render()
            }, 0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        if (pickMode) {
            bar.add(button("用全部") { selected.clear(); render() }, 0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            bar.add(button("完成") { done() }, 0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        body.add(bar)
        info = text("", 13f, dim = true)
        body.add(info)
        grid = GridLayout(this).apply { columnCount = 3 }
        body.add(grid, top = dp(8))
        setContentView(ScrollView(this).apply { addView(body) })
        render()
        if (pickMode) {
            // 挑選模式按返回 = 完成
            onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() = done()
            })
        }
    }

    private fun done() {
        val all = Store.listImages(this).toSet()
        setResult(RESULT_OK, Intent().putStringArrayListExtra("selected", ArrayList(selected.filter { it in all }.sorted())))
        finish()
    }

    private fun render() {
        grid.removeAllViews()
        val names = Store.listImages(this)
        info.text = if (pickMode) {
            (if (selected.isEmpty()) "目前：使用整個圖片庫" else "已選 ${selected.size} 張") +
                "\n點圖片切換選取，長按刪除。逐格動畫會照檔名順序播放，一次加入多張時會保留挑選順序。"
        } else "共 ${names.size} 張。點圖片可預覽或刪除。"

        val cell = (resources.displayMetrics.widthPixels - dp(24)) / 3
        for (name in names) {
            val box = FrameLayout(this)
            val iv = ImageView(this).apply {
                scaleType = ImageView.ScaleType.CENTER_CROP
                setBackgroundColor(Color.parseColor("#22888888"))
            }
            box.addView(iv, FrameLayout.LayoutParams(-1, -1))
            val check = TextView(this).apply {
                text = "✓"
                textSize = 20f
                setTextColor(Color.WHITE)
                gravity = Gravity.CENTER
                setBackgroundColor(Color.parseColor("#995B6CFF"))
                visibility = if (name in selected) android.view.View.VISIBLE else android.view.View.GONE
            }
            box.addView(check, FrameLayout.LayoutParams(-1, -1))
            box.addView(TextView(this).apply {
                text = name
                textSize = 9f
                setTextColor(Color.WHITE)
                setBackgroundColor(Color.parseColor("#88000000"))
                maxLines = 1
                setPadding(dp(4), dp(1), dp(4), dp(1))
            }, FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM))

            box.setOnClickListener {
                if (pickMode) {
                    if (!selected.remove(name)) selected.add(name)
                    check.visibility = if (name in selected) android.view.View.VISIBLE else android.view.View.GONE
                    info.text = (if (selected.isEmpty()) "目前：使用整個圖片庫" else "已選 ${selected.size} 張")
                } else showImage(name)
            }
            box.setOnLongClickListener { confirmDelete(name); true }

            grid.addView(box, GridLayout.LayoutParams().apply {
                width = cell; height = cell
                setMargins(dp(2), dp(2), dp(2), dp(2))
            })

            val file = Store.imageFile(this, name)
            pool.execute {
                val bmp = ImageLoader.thumb(file, cell)
                runOnUiThread { if (bmp != null) iv.setImageBitmap(bmp) }
            }
        }
    }

    private fun showImage(name: String) {
        val iv = ImageView(this).apply {
            adjustViewBounds = true
            setImageDrawable(ImageLoader.load(Store.imageFile(this@GalleryActivity, name), 1200, 1200))
            (drawable as? android.graphics.drawable.AnimatedImageDrawable)?.start()
        }
        AlertDialog.Builder(this)
            .setTitle(name)
            .setView(LinearLayout(this).apply { setPadding(dp(16), dp(8), dp(16), 0); addView(iv) })
            .setPositiveButton("關閉", null)
            .setNegativeButton("刪除") { _, _ -> confirmDelete(name) }
            .show()
    }

    private fun confirmDelete(name: String) {
        AlertDialog.Builder(this)
            .setMessage("刪除 $name？\n（用到它的規則會自動略過這張）")
            .setPositiveButton("刪除") { _, _ ->
                Store.imageFile(this, name).delete()
                selected.remove(name)
                render()
            }
            .setNegativeButton("取消", null)
            .show()
    }

    private fun importUris(uris: List<Uri>) {
        val ts = System.currentTimeMillis() / 1000
        pool.execute {
            val added = mutableListOf<String>()
            uris.forEachIndexed { i, uri ->
                try {
                    val ext = when (contentResolver.getType(uri)) {
                        "image/gif" -> "gif"
                        "image/png" -> "png"
                        "image/webp" -> "webp"
                        "image/heic", "image/heif" -> "heic"
                        else -> "jpg"
                    }
                    val name = "u_${ts}_%03d.$ext".format(i)
                    contentResolver.openInputStream(uri)?.use { input ->
                        Store.imageFile(this, name).outputStream().use { input.copyTo(it) }
                    }
                    added.add(name)
                } catch (_: Exception) {
                }
            }
            runOnUiThread {
                if (pickMode) selected.addAll(added)
                render()
            }
        }
    }

    override fun onDestroy() {
        pool.shutdownNow()
        super.onDestroy()
    }
}
