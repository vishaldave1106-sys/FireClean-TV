package com.vishal.fireclean

import android.app.Activity
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.view.animation.OvershootInterpolator
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import java.io.DataOutputStream

data class BloatTarget(
    val title: String,
    val pkg: String,
    val category: String,
    val safeToDisable: Boolean
)

class MainActivity : Activity() {

    private lateinit var statusBanner: TextView
    private lateinit var adapter: BloatAdapter

    // Curated Xiaomi Fire TV Edition list: ads/telemetry separated from protected Inputs/Appstore/Settings
    private val targets = listOf(
        BloatTarget("Amazon Ad & Promo Banners", "com.amazon.device.sale.service", "Ads & Telemetry (Safe)", true),
        BloatTarget("Advertising ID Tracker", "com.amazon.advertisingidsettings", "Ads & Telemetry (Safe)", true),
        BloatTarget("Fire TV Telemetry (Hedwig)", "com.amazon.hedwig", "Ads & Telemetry (Safe)", true),
        BloatTarget("Amazon Aria Metrics", "com.amazon.aria", "Ads & Telemetry (Safe)", true),
        BloatTarget("Fire TV Recess Recommendations", "com.amazon.recess", "Ads & Telemetry (Safe)", true),
        BloatTarget("Amazon GameCircle (AGS)", "com.amazon.ags.app", "Unused Bloat (Safe)", true),
        BloatTarget("Amazon Photos Screensaver", "com.amazon.bueller.photos", "Unused Bloat (Safe)", true),
        BloatTarget("Freevee / IMDb TV Promo", "com.amazon.imdb.tv.android.app", "Unused Bloat (Safe)", true),
        BloatTarget("Fire OS Inputs & HDMI Switcher", "com.amazon.tv.inputsettings", "Protected System (Keep ON)", false),
        BloatTarget("Amazon Appstore", "com.amazon.venezia", "Protected System (Keep ON)", false),
        BloatTarget("Stock Fire OS Launcher Core", "com.amazon.tv.launcher", "Protected for ≡ Menu (Keep ON)", false)
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.parseColor("#090D16"), Color.parseColor("#111927"))
            )
            setPadding(56, 36, 56, 28)
        }

        val headerRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, 20)
        }

        headerRow.addView(TextView(this).apply {
            text = "🧹 FireClean TV  •  Safe Debloater & Bridge"
            textSize = 24f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })

        headerRow.addView(makeActionPill("⚡ Clean All Safe Bloat", "#1F6FEB") { runBatchClean(true) })
        headerRow.addView(makeActionPill("♻️ Restore All", "#2EA043") { runBatchClean(false) })
        root.addView(headerRow)

        statusBanner = TextView(this).apply {
            text = "Ready • Inputs, Appstore & ≡ Menu are protected from disabling"
            textSize = 14f
            setTextColor(Color.parseColor("#93C5FD"))
            setPadding(24, 14, 24, 14)
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = 20
            }
            background = GradientDrawable().apply {
                cornerRadius = 16f
                setColor(Color.parseColor("#1E293B"))
                setStroke(2, Color.parseColor("#334155"))
            }
        }
        root.addView(statusBanner)

        adapter = BloatAdapter(targets)
        val recycler = RecyclerView(this).apply {
            layoutManager = LinearLayoutManager(this@MainActivity)
            adapter = this@MainActivity.adapter
        }
        root.addView(recycler, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        setContentView(root)
    }
    private fun makeActionPill(label: String, hexColor: String, onClick: () -> Unit): TextView {
        return TextView(this).apply {
            text = label
            textSize = 14f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            isFocusable = true
            isFocusableInTouchMode = true
            setPadding(26, 14, 26, 14)
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                leftMargin = 14
            }
            background = GradientDrawable().apply {
                cornerRadius = 40f
                setColor(Color.parseColor(hexColor))
            }
            setOnFocusChangeListener { v, hasFocus ->
                v.animate().scaleX(if (hasFocus) 1.07f else 1.0f).scaleY(if (hasFocus) 1.07f else 1.0f)
                    .setDuration(150).setInterpolator(OvershootInterpolator(1.5f)).start()
            }
            setOnClickListener { onClick() }
        }
    }

    private fun isPackageEnabled(pkg: String): String {
        return try {
            val state = packageManager.getApplicationEnabledSetting(pkg)
            if (state == PackageManager.COMPONENT_ENABLED_STATE_DISABLED ||
                state == PackageManager.COMPONENT_ENABLED_STATE_DISABLED_USER) "DISABLED" else "ACTIVE"
        } catch (_: Exception) {
            "NOT PRESENT"
        }
    }

    private fun togglePackage(item: BloatTarget) {
        if (!item.safeToDisable) {
            Toast.makeText(this, "Protected: Required for Fire OS Inputs, Appstore & ≡ Menu", Toast.LENGTH_LONG).show()
            return
        }
        val current = isPackageEnabled(item.pkg)
        if (current == "NOT PRESENT") {
            Toast.makeText(this, "Package not installed on this firmware", Toast.LENGTH_SHORT).show()
            return
        }
        val cmd = if (current == "ACTIVE") "pm disable-user --user 0 ${item.pkg}" else "pm enable ${item.pkg}"
        val ok = execShell(cmd)
        statusBanner.text = if (ok) "Executed: $cmd" else "Needs ADB grant once: adb shell pm grant com.vishal.fireclean android.permission.CHANGE_COMPONENT_ENABLED_STATE"
        adapter.notifyDataSetChanged()
    }

    private fun runBatchClean(disable: Boolean) {
        var count = 0
        for (item in targets.filter { it.safeToDisable }) {
            if (isPackageEnabled(item.pkg) == "NOT PRESENT") continue
            val cmd = if (disable) "pm disable-user --user 0 ${item.pkg}" else "pm enable ${item.pkg}"
            if (execShell(cmd)) count++
        }
        statusBanner.text = if (count > 0) {
            "${if (disable) "Disabled" else "Restored"} $count safe bloat packages • Inputs & Appstore untouched"
        } else {
            "Run one-time ADB permission command from Termux to enable in-app toggling"
        }
        adapter.notifyDataSetChanged()
    }

    private fun execShell(cmd: String): Boolean {
        return try {
            val p = Runtime.getRuntime().exec("sh")
            val os = DataOutputStream(p.outputStream)
            os.writeBytes("$cmd\nexit\n")
            os.flush()
            p.waitFor() == 0
        } catch (_: Exception) {
            false
        }
    }

    inner class BloatAdapter(private val list: List<BloatTarget>) : RecyclerView.Adapter<BloatAdapter.RowHolder>() {
        inner class RowHolder(val box: LinearLayout, val title: TextView, val sub: TextView, val badge: TextView) : RecyclerView.ViewHolder(box)

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RowHolder {
            val box = LinearLayout(parent.context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                isFocusable = true
                isFocusableInTouchMode = true
                setPadding(26, 20, 26, 20)
                layoutParams = ViewGroup.MarginLayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    bottomMargin = 12
                }
                background = makeRowBg(false)
            }
            val textCol = LinearLayout(parent.context).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            val title = TextView(parent.context).apply { textSize = 16f; typeface = Typeface.DEFAULT_BOLD; setTextColor(Color.WHITE) }
            val sub = TextView(parent.context).apply { textSize = 13f; setTextColor(Color.parseColor("#94A3B8")); setPadding(0, 4, 0, 0) }
            textCol.addView(title)
            textCol.addView(sub)

            val badge = TextView(parent.context).apply {
                textSize = 12f
                typeface = Typeface.DEFAULT_BOLD
                setPadding(18, 8, 18, 8)
            }
            box.addView(textCol)
            box.addView(badge)

            box.setOnFocusChangeListener { v, hasFocus ->
                v.background = makeRowBg(hasFocus)
                v.animate().scaleX(if (hasFocus) 1.02f else 1.0f).scaleY(if (hasFocus) 1.02f else 1.0f).setDuration(140).start()
            }
            return RowHolder(box, title, sub, badge)
        }

        override fun onBindViewHolder(holder: RowHolder, position: Int) {
            val item = list[position]
            val state = isPackageEnabled(item.pkg)
            holder.title.text = item.title
            holder.sub.text = "${item.pkg}  •  ${item.category}"
            holder.badge.text = state
            holder.badge.setTextColor(if (state == "DISABLED") Color.parseColor("#4ADE80") else if (!item.safeToDisable) Color.parseColor("#60A5FA") else Color.parseColor("#FBBF24"))
            holder.badge.background = GradientDrawable().apply { cornerRadius = 24f; setColor(Color.parseColor("#1E293B")) }
            holder.box.setOnClickListener { togglePackage(item) }
        }

        override fun getItemCount() = list.size

        private fun makeRowBg(focused: Boolean) = GradientDrawable().apply {
            cornerRadius = 18f
            setColor(if (focused) Color.parseColor("#1E293B") else Color.parseColor("#131A26"))
            setStroke(if (focused) 3 else 1, if (focused) Color.WHITE else Color.parseColor("#263244"))
        }
    }
}
