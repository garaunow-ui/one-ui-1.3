package com.oneuivolume.panel

import android.app.Activity
import android.app.AlertDialog
import android.content.ComponentName
import android.content.Intent
import android.media.AudioManager
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {

    private val ACCENT = 0xFF3E91FF.toInt()
    private val GRAY = 0xFF9A9AA0.toInt()
    private lateinit var prefs: Prefs
    private lateinit var statusTv: TextView
    private lateinit var statusBtn: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = Prefs(this)
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(24), dp(16), dp(40))
        }
        setContentView(ScrollView(this).apply {
            setBackgroundColor(Color.BLACK); fitsSystemWindows = true; addView(root)
        })

        root.addView(text("Volume", 34f, Color.WHITE, true).apply { setPadding(dp(8), dp(40), 0, dp(2)) })
        root.addView(text("Panel volume gaya One UI 9 • Dark / White / Liquid Glass", 14f, GRAY).apply { setPadding(dp(8), 0, 0, dp(8)) })

        // --- status ---
        statusTv = text("", 16f, Color.WHITE, true)
        statusBtn = button("Buka Pengaturan Aksesibilitas") {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }
        val statusCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(16), dp(16), dp(16))
            addView(statusTv)
            addView(text("Aktifkan \"One UI Volume\" di Aksesibilitas > Aplikasi terinstal.", 12.5f, GRAY).apply { setPadding(0, dp(4), 0, dp(12)) })
            addView(statusBtn)
        }
        root.addView(card(statusCard))

        // --- pemicu ---
        root.addView(label("PEMICU"))
        root.addView(card(
            switchRow("Geser dari tepi layar", "Geser ke dalam dari tepi untuk memunculkan panel", prefs.edgeEnabled) { prefs.edgeEnabled = it },
            choiceRow("Sisi tepi", listOf("Kiri", "Kanan"), { prefs.edgeSide }) { prefs.edgeSide = it },
            sliderRow("Lebar area pemicu", 8, 48, prefs.edgeWidthDp, " dp") { prefs.edgeWidthDp = it },
            sliderRow("Tinggi area pemicu", 10, 100, prefs.edgeHeightPct, " %") { prefs.edgeHeightPct = it },
            sliderRow("Posisi vertikal", 0, 100, prefs.edgePosPct, " %") { prefs.edgePosPct = it },
            sliderRow("Jarak geser", 8, 80, prefs.edgeDistanceDp, " dp") { prefs.edgeDistanceDp = it },
            switchRow("Tampilkan area pemicu", "Garis biru transparan, buat bantu atur posisi", prefs.edgeVisible) { prefs.edgeVisible = it },
            switchRow("Ganti tombol volume fisik", "Tombol volume membuka panel ini, bukan panel bawaan", prefs.interceptKeys) { prefs.interceptKeys = it }
        ))

        // --- panel ---
        root.addView(label("PANEL"))
        root.addView(card(
            choiceRow("Tema", Themes.names, { prefs.theme }) {
                prefs.theme = it
                VolumeAccessibilityService.instance?.previewPanel()
            },
            sliderRow("Ukuran panel", 80, 130, prefs.panelScalePct, " %", onStop = {
                VolumeAccessibilityService.instance?.previewPanel()
            }) { prefs.panelScalePct = it },
            choiceRow("Sisi panel", listOf("Kiri", "Kanan"), { prefs.panelSide }) { prefs.panelSide = it },
            choiceRow("Bar utama", listOf("Otomatis (Media / Panggilan)") + Streams.all.map { it.label }, { prefs.primary }) { prefs.primary = it },
            sliderRow("Durasi tampil", 1, 8, prefs.timeoutSec, " dtk") { prefs.timeoutSec = it },
            switchRow("Getar halus", "Umpan balik saat level volume berubah", prefs.haptic) { prefs.haptic = it },
            switchRow("Notifikasi penjaga", "Notifikasi tetap tampil selama aksesibilitas aktif supaya app tidak dimatikan sistem. Hilang otomatis kalau aksesibilitas dimatikan.", prefs.keepAlive) { prefs.keepAlive = it },
            switchRow("Refresh rate tertinggi", "Minta layar 90/120 Hz saat panel tampil supaya animasi lebih mulus (kalau HP mendukung)", prefs.highRefresh) { prefs.highRefresh = it }
        ))

        // --- aksi ---
        root.addView(label("LAINNYA"))
        root.addView(card(
            LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(16), dp(16), dp(16), dp(16))
                addView(button("Coba panel sekarang") {
                    val s = VolumeAccessibilityService.instance
                    if (s == null) Toast.makeText(this@MainActivity, "Aktifkan layanan aksesibilitas dulu", Toast.LENGTH_SHORT).show()
                    else s.showPanel()
                })
                addView(View(this@MainActivity), LinearLayout.LayoutParams(1, dp(8)))
                addView(button("Tes: turunkan volume media 1 langkah") {
                    val am = getSystemService(AUDIO_SERVICE) as AudioManager
                    val before = am.getStreamVolume(AudioManager.STREAM_MUSIC)
                    val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                    val target = if (before > 0) before - 1 else 1
                    val after = VolumeOps.set(am, AudioManager.STREAM_MUSIC, target)
                    Toast.makeText(this@MainActivity, "Media: $before -> $after (target $target, maks $max)", Toast.LENGTH_LONG).show()
                })
                addView(text("Supaya bar Dering/Notifikasi bisa diset ke 0 (senyap), beri akses Jangan Ganggu.", 12.5f, GRAY).apply { setPadding(0, dp(12), 0, dp(8)) })
                addView(button("Beri akses Jangan Ganggu") {
                    startActivity(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
                })
                addView(text("Biar makin awet, set baterai app ini ke \"Tidak dibatasi\" / matikan optimasi baterai.", 12.5f, GRAY).apply { setPadding(0, dp(16), 0, dp(8)) })
                addView(button("Atur optimasi baterai") {
                    startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                })
            }
        ))
    }

    override fun onResume() {
        super.onResume()
        val on = isServiceEnabled()
        statusTv.text = if (on) "Layanan aktif" else "Layanan belum aktif"
        statusTv.setTextColor(if (on) 0xFF4CD964.toInt() else 0xFFFF6B6B.toInt())
        statusBtn.visibility = if (on) View.GONE else View.VISIBLE
    }

    private fun isServiceEnabled(): Boolean {
        val list = Settings.Secure.getString(contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: return false
        val me = ComponentName(this, VolumeAccessibilityService::class.java)
        return list.split(':').any { ComponentName.unflattenFromString(it) == me }
    }

    // ---------------- helper UI ----------------
    private fun rounded(color: Int, r: Int) = GradientDrawable().apply { setColor(color); cornerRadius = dpf(r) }

    private fun text(s: String, size: Float, color: Int, bold: Boolean = false) = TextView(this).apply {
        text = s; textSize = size; setTextColor(color)
        if (bold) setTypeface(typeface, android.graphics.Typeface.BOLD)
    }

    private fun label(s: String) = text(s, 12f, GRAY, true).apply { setPadding(dp(12), dp(22), 0, dp(0)) }

    private fun button(s: String, onClick: () -> Unit) = Button(this).apply {
        text = s; isAllCaps = false; setTextColor(Color.WHITE); textSize = 15f
        background = rounded(ACCENT, 22)
        stateListAnimator = null
        setOnClickListener { onClick() }
    }

    private fun card(vararg rows: View): LinearLayout {
        val c = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(0xFF1C1C1E.toInt(), 26)
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) }
        }
        rows.forEachIndexed { i, r ->
            if (i > 0) c.addView(View(this).apply {
                setBackgroundColor(0xFF2C2C2E.toInt())
                layoutParams = LinearLayout.LayoutParams(-1, 1).apply { marginStart = dp(16); marginEnd = dp(16) }
            })
            c.addView(r)
        }
        return c
    }

    private fun row() = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setPadding(dp(16), dp(14), dp(16), dp(14))
    }

    private fun switchRow(title: String, sub: String?, value: Boolean, onChange: (Boolean) -> Unit): View {
        val r = row()
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        col.addView(text(title, 16f, Color.WHITE))
        if (sub != null) col.addView(text(sub, 12.5f, GRAY))
        r.addView(col, LinearLayout.LayoutParams(0, -2, 1f))
        val sw = Switch(this).apply { isChecked = value; setOnCheckedChangeListener { _, c -> onChange(c) } }
        r.addView(sw)
        r.setOnClickListener { sw.toggle() }
        return r
    }

    private fun sliderRow(title: String, lo: Int, hi: Int, value: Int, unit: String, onStop: (() -> Unit)? = null, onChange: (Int) -> Unit): View {
        val c = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(12), dp(16), dp(8))
        }
        val head = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val valueTv = text("$value$unit", 14f, ACCENT)
        head.addView(text(title, 16f, Color.WHITE), LinearLayout.LayoutParams(0, -2, 1f))
        head.addView(valueTv)
        val sb = SeekBar(this)
        sb.max = hi - lo
        sb.progress = value - lo
        sb.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(s: SeekBar?, p: Int, fromUser: Boolean) {
                val v = p + lo
                valueTv.text = "$v$unit"
                if (fromUser) onChange(v)
            }
            override fun onStartTrackingTouch(s: SeekBar?) {}
            override fun onStopTrackingTouch(s: SeekBar?) { onStop?.invoke() }
        })
        c.addView(head); c.addView(sb)
        return c
    }

    private fun choiceRow(title: String, options: List<String>, get: () -> Int, set: (Int) -> Unit): View {
        val r = row()
        val valueTv = text(options[get().coerceIn(0, options.size - 1)], 14f, ACCENT)
        r.addView(text(title, 16f, Color.WHITE), LinearLayout.LayoutParams(0, -2, 1f))
        r.addView(valueTv)
        r.setOnClickListener {
            AlertDialog.Builder(this, android.R.style.Theme_Material_Dialog_Alert)
                .setTitle(title)
                .setSingleChoiceItems(options.toTypedArray(), get()) { d, w ->
                    set(w); valueTv.text = options[w]; d.dismiss()
                }.show()
        }
        return r
    }
}
