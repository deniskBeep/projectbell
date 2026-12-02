package ru.schoolbell.widget

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView

class MainActivity : Activity() {
    private val prefs by lazy { getSharedPreferences("widget_style", MODE_PRIVATE) }
    private lateinit var opacityLabel: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 48, 32, 32)
            gravity = Gravity.CENTER_HORIZONTAL
        }
        root.addView(TextView(this).apply { text = "Оформление виджета"; textSize = 24f })
        root.addView(TextView(this).apply {
            text = "Выбери фотографию из галереи — она станет фоном школьного таймера."
            textSize = 16f
            setPadding(0, 20, 0, 20)
        })
        root.addView(Button(this).apply {
            text = "Выбрать фон из галереи"
            setOnClickListener {
                val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    type = "image/*"
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
                }
                startActivityForResult(intent, REQUEST_IMAGE)
            }
        })
        opacityLabel = TextView(this)
        root.addView(opacityLabel.apply { setPadding(0, 24, 0, 8) })
        val seek = SeekBar(this).apply {
            max = 100
            progress = prefs.getInt(KEY_OPACITY, 100)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(bar: SeekBar?, value: Int, fromUser: Boolean) {
                    opacityLabel.text = "Прозрачность фотографии: $value%"
                    if (fromUser) {
                        prefs.edit().putInt(KEY_OPACITY, value).apply()
                        refreshWidget()
                    }
                }
                override fun onStartTrackingTouch(bar: SeekBar?) {}
                override fun onStopTrackingTouch(bar: SeekBar?) {}
            })
        }
        root.addView(seek)
        root.addView(Button(this).apply {
            text = "Убрать фотографию"
            setOnClickListener {
                prefs.edit().remove(KEY_IMAGE).apply()
                refreshWidget()
            }
        })
        root.addView(TextView(this).apply {
            text = "Изменения применяются к виджету автоматически."
            textSize = 13f
            setPadding(0, 24, 0, 0)
        })
        setContentView(root)
        opacityLabel.text = "Прозрачность фотографии: ${seek.progress}%"
        refreshWidget()
    }

    @Deprecated("Deprecated in Android API, kept for compatibility with the current project")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQUEST_IMAGE && resultCode == RESULT_OK) {
            val uri: Uri = data?.data ?: return
            try {
                contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (_: SecurityException) {
                // Some document providers do not offer persistable permissions.
            }
            prefs.edit().putString(KEY_IMAGE, uri.toString()).apply()
            refreshWidget()
        }
    }

    private fun refreshWidget() {
        sendBroadcast(Intent(this, SchoolWidgetProvider::class.java).setAction(SchoolWidgetProvider.ACTION_UPDATE))
    }

    companion object {
        private const val REQUEST_IMAGE = 501
        const val KEY_IMAGE = "background_image_uri"
        const val KEY_OPACITY = "background_opacity"
    }
}
