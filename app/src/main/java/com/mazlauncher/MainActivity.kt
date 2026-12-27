package com.mazlauncher

import android.app.Activity
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.widget.*
import android.text.Editable
import android.text.TextWatcher
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : Activity() {

    companion object {
        const val HOST_ID = 2048
        const val PICK_WIDGET = 4101
        const val BIND_WIDGET = 4102
        const val CONFIG_WIDGET = 4103
    }

    private val bg = Color.rgb(13, 10, 28)
    private val panel = Color.rgb(29, 22, 52)
    private val accent = Color.rgb(157, 111, 255)

    private lateinit var root: LinearLayout
    private lateinit var widgetContainer: LinearLayout
    private lateinit var host: AppWidgetHost
    private lateinit var manager: AppWidgetManager

    private var pendingWidgetId = -1
    private var listening = false

    private val preferences by lazy {
        getSharedPreferences("mazlauncher", MODE_PRIVATE)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        host = AppWidgetHost(this, HOST_ID)
        manager = AppWidgetManager.getInstance(this)

        window.statusBarColor = bg
        window.navigationBarColor = bg

        showHome()
    }

    override fun onStart() {
        super.onStart()
        if (!listening) {
            host.startListening()
            listening = true
        }
    }

    override fun onStop() {
        if (listening) {
            host.stopListening()
            listening = false
        }
        super.onStop()
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()

    private fun rounded(color: Int): GradientDrawable =
        GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(18).toFloat()
        }

    private fun text(
        value: String,
        size: Float,
        color: Int = Color.WHITE,
        bold: Boolean = false
    ) = TextView(this).apply {
        text = value
        textSize = size
        setTextColor(color)
        gravity = Gravity.CENTER_VERTICAL
        if (bold) setTypeface(null, Typeface.BOLD)
    }

    private fun button(value: String, action: () -> Unit) =
        TextView(this).apply {
            text = value
            textSize = 16f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setPadding(dp(14), dp(14), dp(14), dp(14))
            background = rounded(panel)
            isClickable = true
            isFocusable = true
            setOnClickListener { action() }
        }

    private fun gap(parent: LinearLayout, height: Int = 12) {
        parent.addView(
            android.view.View(this),
            LinearLayout.LayoutParams(1, dp(height))
        )
    }

    private fun makeRoot(): LinearLayout =
        LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(18), dp(18), dp(18))
            setBackgroundColor(bg)
        }

    private fun showHome() {
        root = makeRoot()

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        header.addView(
            text("MAZLAUNCHER", 23f, accent, true),
            LinearLayout.LayoutParams(0, dp(48), 1f)
        )
        header.addView(text("1.0", 14f, Color.LTGRAY))
        root.addView(header)

        val scroll = ScrollView(this)
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        scroll.addView(content)

        val clock = text(
            SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date()),
            44f,
            Color.WHITE,
            true
        )
        clock.gravity = Gravity.CENTER
        content.addView(clock)

        val date = text(
            SimpleDateFormat(
                "EEEE, d MMMM yyyy",
                Locale.getDefault()
            ).format(Date()),
            15f,
            Color.LTGRAY
        )
        date.gravity = Gravity.CENTER
        content.addView(date)

        gap(content, 22)

        val search = EditText(this).apply {
            hint = "Поиск приложений..."
            setTextColor(Color.WHITE)
            setHintTextColor(Color.GRAY)
            setSingleLine(true)
            setPadding(dp(16), dp(12), dp(16), dp(12))
            background = rounded(panel)
        }
        content.addView(search, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(52)
        ))
        search.setOnClickListener { showApps() }

        gap(content, 18)
        content.addView(button("▦   Все приложения") { showApps() })
        gap(content, 10)
        content.addView(button("＋   Добавить виджет") {
            pickWidget()
        })
        gap(content, 10)
        content.addView(button("⚙   Настройки") { showSettings() })

        gap(content, 20)
        content.addView(text("Мои виджеты", 19f, accent, true))
        gap(content, 8)

        widgetContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        content.addView(widgetContainer)

        restoreWidgets()

        root.addView(scroll, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
        ))

        setContentView(root)
    }

    private fun savedIds(): MutableSet<String> {
        return preferences.getStringSet("widget_ids", emptySet())
            ?.toMutableSet() ?: mutableSetOf()
    }

    private fun saveWidgetId(id: Int) {
        val ids = savedIds()
        ids.add(id.toString())
        preferences.edit().putStringSet("widget_ids", ids).apply()
    }

    private fun restoreWidgets() {
        for (value in savedIds()) {
            val id = value.toIntOrNull() ?: continue
            addWidgetView(id)
        }
    }

    private fun pickWidget() {
        try {
            val id = host.allocateAppWidgetId()
            val intent = Intent(AppWidgetManager.ACTION_APPWIDGET_PICK)
            intent.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
            startActivityForResult(intent, PICK_WIDGET)
        } catch (e: Exception) {
            Toast.makeText(
                this,
                "Не удалось открыть список виджетов",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    @Deprecated("Deprecated Android activity result API")
    override fun onActivityResult(
        requestCode: Int,
        resultCode: Int,
        data: Intent?
    ) {
        super.onActivityResult(requestCode, resultCode, data)

        when (requestCode) {
            PICK_WIDGET -> {
                val id = data?.getIntExtra(
                    AppWidgetManager.EXTRA_APPWIDGET_ID,
                    -1
                ) ?: -1

                if (resultCode != RESULT_OK || id == -1) {
                    if (id != -1) host.deleteAppWidgetId(id)
                    return
                }

                bindWidget(id)
            }

            BIND_WIDGET -> {
                if (resultCode == RESULT_OK) {
                    configureWidget(pendingWidgetId)
                } else {
                    if (pendingWidgetId != -1) {
                        host.deleteAppWidgetId(pendingWidgetId)
                    }
                }
            }

            CONFIG_WIDGET -> {
                if (resultCode == RESULT_OK && pendingWidgetId != -1) {
                    saveWidgetId(pendingWidgetId)
                    addWidgetView(pendingWidgetId)
                }
                pendingWidgetId = -1
            }
        }
    }

    private fun bindWidget(id: Int) {
        val info = manager.getAppWidgetInfo(id)

        if (info == null) {
            host.deleteAppWidgetId(id)
            return
        }

        pendingWidgetId = id

        if (manager.bindAppWidgetIdIfAllowed(id, info.provider)) {
            configureWidget(id)
        } else {
            val intent = Intent(AppWidgetManager.ACTION_APPWIDGET_BIND)
            intent.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
            intent.putExtra(
                AppWidgetManager.EXTRA_APPWIDGET_PROVIDER,
                info.provider
            )
            startActivityForResult(intent, BIND_WIDGET)
        }
    }

    private fun configureWidget(id: Int) {
        val info: AppWidgetProviderInfo? = manager.getAppWidgetInfo(id)

        if (info == null) {
            host.deleteAppWidgetId(id)
            pendingWidgetId = -1
            return
        }

        if (info.configure != null) {
            val intent = Intent().apply {
                component = info.configure
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
            }
            startActivityForResult(intent, CONFIG_WIDGET)
        } else {
            saveWidgetId(id)
            addWidgetView(id)
            pendingWidgetId = -1
        }
    }

    private fun addWidgetView(id: Int) {
        val info = manager.getAppWidgetInfo(id) ?: return

        try {
            val view = host.createView(this, id, info)
            view.setAppWidget(id, info)

            val params = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
            params.bottomMargin = dp(12)

            widgetContainer.addView(view, params)
        } catch (e: Exception) {
            Toast.makeText(
                this,
                "Не удалось показать виджет",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    private fun showApps() {
        root = makeRoot()

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        header.addView(
            text("Приложения", 25f, accent, true),
            LinearLayout.LayoutParams(0, dp(48), 1f)
        )

        root.addView(header)

        gap(root, 8)

        val search = EditText(this).apply {
            hint = "Поиск приложений..."
            setTextColor(Color.WHITE)
            setHintTextColor(Color.GRAY)
            textSize = 15f
            setSingleLine(true)
            imeOptions = android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH
            setPadding(dp(16), dp(12), dp(16), dp(12))
            background = rounded(panel)
        }

        root.addView(
            search,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(52)
            )
        )

        gap(root, 12)

        val scroll = ScrollView(this).apply {
            isFillViewport = true
        }

        val grid = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }

        scroll.addView(grid)

        root.addView(
            scroll,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        )

        val empty = text(
            "Приложения не найдены",
            16f,
            Color.LTGRAY
        ).apply {
            gravity = Gravity.CENTER
            visibility = android.view.View.GONE
        }

        root.addView(
            empty,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(70)
            )
        )

        fun fill(query: String) {
            grid.removeAllViews()

            val intent = Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_LAUNCHER)
            }

            val apps = packageManager.queryIntentActivities(intent, 0)
                .distinctBy { it.activityInfo.packageName }
                .filter {
                    it.loadLabel(packageManager).toString()
                        .contains(query.trim(), ignoreCase = true)
                }
                .sortedBy {
                    it.loadLabel(packageManager).toString().lowercase()
                }

            empty.visibility =
                if (apps.isEmpty()) android.view.View.VISIBLE
                else android.view.View.GONE

            val columns = 4

            apps.chunked(columns).forEach { group ->
                val row = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.TOP
                }

                group.forEach { app ->
                    val cell = LinearLayout(this).apply {
                        orientation = LinearLayout.VERTICAL
                        gravity = Gravity.CENTER
                        setPadding(dp(3), dp(8), dp(3), dp(8))
                        isClickable = true
                        isFocusable = true
                        background = android.util.TypedValue().let {
                            val out = android.util.TypedValue()
                            theme.resolveAttribute(
                                android.R.attr.selectableItemBackground,
                                out,
                                true
                            )
                            if (out.resourceId != 0)
                                getDrawable(out.resourceId)
                            else null
                        }

                        setOnClickListener {
                            val launch = packageManager
                                .getLaunchIntentForPackage(
                                    app.activityInfo.packageName
                                )

                            if (launch != null) {
                                launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                startActivity(launch)
                            }
                        }
                    }

                    val icon = ImageView(this).apply {
                        setImageDrawable(app.loadIcon(packageManager))
                        scaleType = ImageView.ScaleType.FIT_CENTER
                    }

                    cell.addView(
                        icon,
                        LinearLayout.LayoutParams(dp(48), dp(48))
                    )

                    val label = text(
                        app.loadLabel(packageManager).toString(),
                        11f,
                        Color.WHITE
                    ).apply {
                        gravity = Gravity.CENTER
                        maxLines = 2
                        ellipsize = android.text.TextUtils.TruncateAt.END
                    }

                    cell.addView(
                        label,
                        LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            dp(34)
                        )
                    )

                    row.addView(
                        cell,
                        LinearLayout.LayoutParams(0, dp(96), 1f)
                    )
                }

                repeat(columns - group.size) {
                    row.addView(
                        android.view.View(this),
                        LinearLayout.LayoutParams(0, dp(96), 1f)
                    )
                }

                grid.addView(
                    row,
                    LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    )
                )
            }
        }

        fill("")

        search.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(
                s: CharSequence?, start: Int, count: Int, after: Int
            ) {}

            override fun onTextChanged(
                s: CharSequence?, start: Int, before: Int, count: Int
            ) {
                fill(s?.toString() ?: "")
                scroll.scrollTo(0, 0)
            }

            override fun afterTextChanged(s: Editable?) {}
        })

        gap(root, 8)

        root.addView(
            button("⌂   На главный экран") {
                showHome()
            }
        )

        setContentView(root)
    }

    private fun showSettings() {
        root = makeRoot()
        root.addView(text("Настройки", 26f, accent, true))
        gap(root)

        root.addView(button("Обновить список приложений") {
            showApps()
        })
        gap(root)

        root.addView(button("Добавить виджет") {
            showHome()
            pickWidget()
        })
        gap(root)

        root.addView(button("О MazLauncher 1.0") {
            showAbout()
        })
        gap(root)

        root.addView(button("Назад") { showHome() })
        setContentView(root)
    }

    private fun showAbout() {
        root = makeRoot()
        root.addView(text("MazLauncher 1.0", 27f, accent, true))
        gap(root)
        root.addView(text(
            "Android Launcher на Kotlin.\n\n" +
            "• Рабочий стол\n" +
            "• Меню приложений\n" +
            "• Поиск приложений\n" +
            "• Поддержка Android-виджетов\n" +
            "• Сохранение добавленных виджетов",
            16f,
            Color.LTGRAY
        ))
        gap(root)
        root.addView(button("Назад") { showHome() })
        setContentView(root)
    }

    @Deprecated("Deprecated Android back API")
    override fun onBackPressed() {
        showHome()
    }
}
