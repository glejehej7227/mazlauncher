package com.mazlauncher
import android.os.Looper
import android.location.LocationManager
import android.location.LocationListener
import android.location.Location
import android.content.pm.PackageManager
import android.Manifest
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import android.net.Uri
import android.app.AlertDialog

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
    const val WEATHER_PERMISSION_REQUEST = 5201
    }

    private val bg = Color.rgb(13, 10, 28)
    private val panel = Color.rgb(29, 22, 52)
    private val accent = Color.rgb(157, 111, 255)

    private lateinit var root: LinearLayout
    private lateinit var widgetContainer: LinearLayout
    private lateinit var host: AppWidgetHost
    private lateinit var manager: AppWidgetManager

    private var pendingWidgetId = -1
    private lateinit var weatherText: TextView
    private var listening = false

    // MAZ_SWIPE_SYSTEM
    private var currentScreen = "home"
    private var homePage = 0
private var swipeStartX = 0f
    private var swipeStartY = 0f

    private var multiFingerGesture = false

    override fun dispatchTouchEvent(
        event: android.view.MotionEvent
    ): Boolean {
        if (currentScreen == "apps" || currentFocus is EditText) {
            return super.dispatchTouchEvent(event)
        }

        when (event.actionMasked) {
            android.view.MotionEvent.ACTION_DOWN -> {
                swipeStartX = event.x
                swipeStartY = event.y
                multiFingerGesture = false
            }

            android.view.MotionEvent.ACTION_POINTER_DOWN -> {
                if (event.pointerCount >= 2) {
                    multiFingerGesture = true
                }
            }

            android.view.MotionEvent.ACTION_UP -> {
                val dx = event.x - swipeStartX
                val dy = event.y - swipeStartY
                val threshold = dp(55)

                if (multiFingerGesture) {
                    showSettings()
                    multiFingerGesture = false
                    return true
                }

                if (maxOf(
                    kotlin.math.abs(dx),
                    kotlin.math.abs(dy)
                ) > threshold) {
                    if (kotlin.math.abs(dy) > kotlin.math.abs(dx)) {
                        if (dy < -threshold) {
                            showApps()
                            return true
                        }

                        if (dy > threshold) {
                            showSettings()
                            return true
                        }
                    } else {
                        if (dx > threshold && currentScreen == "home" && homePage > 0) {
                            homePage--
                            showHome()
                            return true
                        }

                        if (dx > threshold && currentScreen != "home") {
                            showHome()
                            return true
                        }

                        if (dx < -threshold) {
                            if (currentScreen == "home" && homePage < 2) {
                                homePage++
                                showHome()
                                return true
                            }
                            showApps()
                            return true
                        }
                    }
                }
            }

            android.view.MotionEvent.ACTION_CANCEL -> {
                multiFingerGesture = false
            }
        }

        return super.dispatchTouchEvent(event)
    }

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
            setOnLongClickListener {
                showDesktopMenu()
                true
            }
        }

    private fun attachGlobalLongPress(view: android.view.View) {
        view.isLongClickable = true
        view.setOnLongClickListener {
            showDesktopMenu()
            true
        }

        if (view is ViewGroup) {
            for (i in 0 until view.childCount) {
                attachGlobalLongPress(view.getChildAt(i))
            }
        }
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
            isLongClickable = true
            setOnLongClickListener {
                showDesktopMenu()
                true
            }
        }


    private fun showHome() {
        currentScreen = "home"
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(12), dp(16), dp(8))
            try {
                background = android.app.WallpaperManager
                    .getInstance(this@MainActivity).drawable
            } catch (_: Exception) {
                setBackgroundColor(bg)
            }
        }

        window.statusBarColor = Color.TRANSPARENT
        window.navigationBarColor = Color.TRANSPARENT
        window.decorView.systemUiVisibility =
            android.view.View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
            android.view.View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
            android.view.View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION

        val clock = text(
            SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date()),
            48f, Color.WHITE, true
        ).apply { gravity = Gravity.CENTER }

        root.addView(clock, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(85)
        ))

        val date = text(
            SimpleDateFormat("EEEE, d MMMM", Locale.getDefault())
                .format(Date()),
            15f, Color.WHITE
        ).apply { gravity = Gravity.CENTER }

        root.addView(date, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(32)
        ))

        val scroll = ScrollView(this)
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        scroll.addView(content)

        val intent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }

        val apps = packageManager.queryIntentActivities(intent, 0)
            .distinctBy { it.activityInfo.packageName }
            .sortedBy {
                it.loadLabel(packageManager).toString().lowercase()
            }

        val grid = android.widget.GridLayout(this).apply {
            columnCount = 4
            alignmentMode = android.widget.GridLayout.ALIGN_BOUNDS
            useDefaultMargins = true
        }

        apps.drop(homePage * 16).take(16).forEach { app ->
            val cell = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setPadding(dp(4), dp(8), dp(4), dp(8))
                setOnClickListener {
                    packageManager.getLaunchIntentForPackage(
                        app.activityInfo.packageName
                    )?.let { startActivity(it) }
                }
            }

            val icon = ImageView(this).apply {
                setImageDrawable(app.loadIcon(packageManager))
                scaleType = ImageView.ScaleType.FIT_CENTER
            }
            cell.addView(icon, LinearLayout.LayoutParams(dp(48), dp(48)))

            val label = text(
                app.loadLabel(packageManager).toString(),
                11f, Color.WHITE
            ).apply {
                gravity = Gravity.CENTER
                maxLines = 2
                ellipsize = android.text.TextUtils.TruncateAt.END
            }
            cell.addView(label, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(34)
            ))

            grid.addView(cell, android.widget.GridLayout.LayoutParams().apply {
                width = 0
                height = dp(94)
                columnSpec = android.widget.GridLayout.spec(
                    android.widget.GridLayout.UNDEFINED, 1f
                )
            })
        }

        content.addView(grid)

        val pageIndicator = text(
            (0..2).joinToString("   ") {
                if (it == homePage) "●" else "○"
            },
            15f,
            Color.WHITE
        ).apply {
            gravity = Gravity.CENTER
        }

        content.addView(
            pageIndicator,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(30)
            )
        )

        gap(content, 12)

        widgetContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        content.addView(widgetContainer)
        restoreWidgets()

        root.addView(scroll, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
        ))

        val dock = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            background = rounded(0x66000000)
            setPadding(dp(8), dp(8), dp(8), dp(8))
        }

        apps.take(4).forEach { app ->
            val icon = ImageView(this).apply {
                setImageDrawable(app.loadIcon(packageManager))
                setPadding(dp(10), dp(8), dp(10), dp(8))
                scaleType = ImageView.ScaleType.FIT_CENTER
                setOnClickListener {
                    packageManager.getLaunchIntentForPackage(
                        app.activityInfo.packageName
                    )?.let { startActivity(it) }
                }
            }
            dock.addView(icon, LinearLayout.LayoutParams(0, dp(58), 1f))
        }


root.addView(dock, LinearLayout.LayoutParams(
    ViewGroup.LayoutParams.MATCH_PARENT, dp(66)
))

// MAZ_LAUNCHER_BOTTOM_NAV
val navigation = LinearLayout(this).apply {
    orientation = LinearLayout.HORIZONTAL
    gravity = Gravity.CENTER
    background = rounded(0x66000000)
    setPadding(dp(4), dp(4), dp(4), dp(4))
}

navigation.addView(
    button("▦ Виджеты") { showWidgets() },
    LinearLayout.LayoutParams(0, dp(52), 1f)
)
navigation.addView(
    button("⚙ Настройки") { showSettings() },
    LinearLayout.LayoutParams(0, dp(52), 1f)
)

root.addView(navigation, LinearLayout.LayoutParams(
    ViewGroup.LayoutParams.MATCH_PARENT, dp(60)
))


        root.setOnLongClickListener {
            showDesktopMenu()
            true
        }
        content.setOnLongClickListener {
            showDesktopMenu()
            true
        }

        attachGlobalLongPress(root)

        setContentView(root)
    }

    private fun showDesktopMenu() {
        AlertDialog.Builder(this)
            .setTitle("Рабочий стол")
            .setItems(arrayOf(
                "Виджеты",
                "Обои",
                "Настройки рабочего стола",
                "Все приложения"
            )) { _, which ->
                when (which) {
                    0 -> pickWidget()
                    1 -> startActivity(
                        Intent(Intent.ACTION_SET_WALLPAPER)
                    )
                    2 -> showSettings()
                    3 -> showApps()
                }
            }
            .show()
    }


        // MAZ_PIXEL_WEATHER
    private fun requestWeatherLocation() {
        val coarse = checkSelfPermission(
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        val fine = checkSelfPermission(
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        if (!coarse && !fine) {
            requestPermissions(
                arrayOf(
                    Manifest.permission.ACCESS_COARSE_LOCATION,
                    Manifest.permission.ACCESS_FINE_LOCATION
                ),
                WEATHER_PERMISSION_REQUEST
            )
            return
        }

        try {
            val lm = getSystemService(LOCATION_SERVICE) as LocationManager
            val providers = mutableListOf<String>()

            if (coarse) providers.add(LocationManager.NETWORK_PROVIDER)
            if (fine) providers.add(LocationManager.GPS_PROVIDER)

            var best: Location? = null

            for (provider in providers) {
                try {
                    val location = lm.getLastKnownLocation(provider)
                    if (location != null &&
                        (best == null || location.time > best!!.time)) {
                        best = location
                    }
                } catch (_: Exception) {}
            }

            if (best != null) {
                loadWeather(best!!.latitude, best!!.longitude)
                return
            }

            weatherText.text = "Получаем местоположение..."

            val listener = object : LocationListener {
                override fun onLocationChanged(location: Location) {
                    try {
                        lm.removeUpdates(this)
                    } catch (_: Exception) {}
                    loadWeather(location.latitude, location.longitude)
                }

                override fun onProviderEnabled(provider: String) {}
                override fun onProviderDisabled(provider: String) {}
                override fun onStatusChanged(
                    provider: String?,
                    status: Int,
                    extras: android.os.Bundle?
                ) {}
            }

            var requested = false
            for (provider in providers) {
                try {
                    if (lm.isProviderEnabled(provider)) {
                        lm.requestSingleUpdate(
                            provider, listener, Looper.getMainLooper()
                        )
                        requested = true
                    }
                } catch (_: Exception) {}
            }

            if (!requested) {
                weatherText.text = "Включи геолокацию в настройках Android"
            }

        } catch (_: Exception) {
            weatherText.text = "Не удалось получить местоположение"
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(
            requestCode, permissions, grantResults
        )

        if (requestCode == WEATHER_PERMISSION_REQUEST) {
            if (grantResults.any {
                it == PackageManager.PERMISSION_GRANTED
            }) {
                    } else {
                weatherText.text = "Разреши геолокацию для отображения погоды"
            }
        }
    }

    private fun loadWeather(latitude: Double, longitude: Double) {
        Thread {
            try {
                val address =
                    "https://api.open-meteo.com/v1/forecast" +
                    "?latitude=$latitude&longitude=$longitude" +
                    "&current=temperature_2m,weather_code,wind_speed_10m" +
                    "&timezone=auto"

                val connection = URL(address).openConnection()
                    as HttpURLConnection

                connection.connectTimeout = 10000
                connection.readTimeout = 10000
                connection.requestMethod = "GET"

                val result = connection.inputStream.bufferedReader().use {
                    it.readText()
                }
                connection.disconnect()

                val current = JSONObject(result).getJSONObject("current")
                val temperature = current.getDouble("temperature_2m")
                val wind = current.getDouble("wind_speed_10m")
                val code = current.getInt("weather_code")

                val description = when (code) {
                    0 -> "Ясно"
                    1, 2 -> "Переменная облачность"
                    3 -> "Облачно"
                    45, 48 -> "Туман"
                    51, 53, 55, 56, 57 -> "Морось"
                    61, 63, 65, 66, 67 -> "Дождь"
                    71, 73, 75, 77 -> "Снег"
                    80, 81, 82 -> "Ливень"
                    85, 86 -> "Снегопад"
                    95, 96, 99 -> "Гроза"
                    else -> "Погода обновлена"
                }

                runOnUiThread {
                    weatherText.text =
                        "$description  •  ${temperature.toInt()}°C\n" +
                        "Ветер: ${wind.toInt()} км/ч"
                }

            } catch (_: Exception) {
                runOnUiThread {
                    weatherText.text = "Погода временно недоступна"
                }
            }
        }.start()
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
                if (currentScreen == "widgets") showHome()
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
            if (currentScreen == "widgets") showHome()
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
        currentScreen = "apps"
        root = makeRoot()

        data class AppEntry(
            val packageName: String,
            val label: String,
            val icon: android.graphics.drawable.Drawable
        )

        val handler = android.os.Handler(Looper.getMainLooper())
        val generation = java.util.concurrent.atomic.AtomicInteger(0)
        val screenRoot = root

        var cachedApps: List<AppEntry>? = null
        var pendingSearch: Runnable? = null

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

        root.addView(search, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(52)
        ))

        gap(root, 12)

        val scroll = ScrollView(this).apply {
            isFillViewport = true
        }

        val grid = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        scroll.addView(grid)

        root.addView(scroll, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
        ))

        val empty = text("Приложения не найдены", 16f, Color.LTGRAY).apply {
            gravity = Gravity.CENTER
            visibility = android.view.View.GONE
        }

        root.addView(empty, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(70)
        ))

        fun showOptions(app: AppEntry) {
            android.app.AlertDialog.Builder(this@MainActivity)
                .setTitle(app.label)
                .setItems(arrayOf(
                    "Информация о приложении",
                    "Поделиться приложением"
                )) { _, which ->
                    if (which == 0) {
                        startActivity(Intent(
                            android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.parse("package:${app.packageName}")
                        ))
                    } else {
                        val share = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, app.packageName)
                        }
                        startActivity(Intent.createChooser(share, "Поделиться"))
                    }
                }.show()
        }

        fun renderApps(apps: List<AppEntry>) {
            grid.removeAllViews()

            empty.visibility = if (apps.isEmpty())
                android.view.View.VISIBLE else android.view.View.GONE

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

                        val out = android.util.TypedValue()
                        theme.resolveAttribute(
                            android.R.attr.selectableItemBackground,
                            out, true
                        )
                        background = if (out.resourceId != 0)
                            getDrawable(out.resourceId) else null

                        setOnClickListener {
                            val launch =
                                packageManager.getLaunchIntentForPackage(app.packageName)
                            if (launch != null) startActivity(launch)
                        }

                        setOnLongClickListener {
                            showOptions(app)
                            true
                        }

                        var sx = 0f
                        var sy = 0f

                        setOnTouchListener { _, event ->
                            when (event.action) {
                                android.view.MotionEvent.ACTION_DOWN -> {
                                    sx = event.rawX
                                    sy = event.rawY
                                    false
                                }
                                android.view.MotionEvent.ACTION_UP -> {
                                    val dx = event.rawX - sx
                                    val dy = event.rawY - sy

                                    if (kotlin.math.abs(dx) > dp(55) &&
                                        kotlin.math.abs(dx) >
                                        kotlin.math.abs(dy) * 1.3f
                                    ) {
                                        if (dx > 0) {
                                            startActivity(Intent(
                                                android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                                Uri.parse("package:${app.packageName}")
                                            ))
                                        } else {
                                            showOptions(app)
                                        }
                                        true
                                    } else false
                                }
                                else -> false
                            }
                        }
                    }

                    val icon = ImageView(this).apply {
                        setImageDrawable(app.icon)
                        scaleType = ImageView.ScaleType.FIT_CENTER
                    }

                    cell.addView(icon, LinearLayout.LayoutParams(
                        dp(48), dp(48)
                    ))

                    val label = text(app.label, 11f, Color.WHITE).apply {
                        gravity = Gravity.CENTER
                        maxLines = 2
                        ellipsize = android.text.TextUtils.TruncateAt.END
                    }

                    cell.addView(label, LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, dp(34)
                    ))

                    row.addView(cell, LinearLayout.LayoutParams(
                        0, dp(96), 1f
                    ))
                }

                repeat(columns - group.size) {
                    row.addView(android.view.View(this),
                        LinearLayout.LayoutParams(0, dp(96), 1f))
                }

                grid.addView(row, LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ))
            }
        }

        fun scheduleSearch(query: String) {
            val request = generation.incrementAndGet()

            pendingSearch?.let { handler.removeCallbacks(it) }

            val task = Runnable {
                Thread {
                    try {
                        if (cachedApps == null) {
                            val intent = Intent(Intent.ACTION_MAIN).apply {
                                addCategory(Intent.CATEGORY_LAUNCHER)
                            }

                            cachedApps =
                                packageManager.queryIntentActivities(intent, 0)
                                    .distinctBy {
                                        it.activityInfo.packageName
                                    }
                                    .map { info ->
                                        AppEntry(
                                            info.activityInfo.packageName,
                                            info.loadLabel(packageManager).toString(),
                                            info.loadIcon(packageManager)
                                        )
                                    }
                                    .sortedBy {
                                        it.label.lowercase(Locale.ROOT)
                                    }
                        }

                        val q = query.trim()
                        val results = cachedApps!!.filter {
                            it.label.contains(q, ignoreCase = true) ||
                            it.packageName.contains(q, ignoreCase = true)
                        }

                        runOnUiThread {
                            if (generation.get() == request &&
                                root === screenRoot &&
                                currentScreen == "apps"
                            ) {
                                renderApps(results)
                                scroll.scrollTo(0, 0)
                            }
                        }
                    } catch (e: Exception) {
                        runOnUiThread {
                            if (generation.get() == request &&
                                root === screenRoot
                            ) {
                                empty.visibility = android.view.View.VISIBLE
                            }
                        }
                    }
                }.start()
            }

            pendingSearch = task
            handler.postDelayed(task, 200L)
        }

        search.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(
                s: CharSequence?, start: Int, count: Int, after: Int
            ) {}

            override fun onTextChanged(
                s: CharSequence?, start: Int, before: Int, count: Int
            ) {
                scheduleSearch(s?.toString() ?: "")
            }

            override fun afterTextChanged(s: Editable?) {}
        })

        gap(root, 8)

        root.addView(button("⌂   На главный экран") {
            showHome()
        })

        attachGlobalLongPress(root)
        setContentView(root)
        scheduleSearch("")
    }
    private fun showWidgets() {
        currentScreen = "widgets"
        root = makeRoot()

        root.addView(text("Все виджеты", 27f, accent, true))
        gap(root, 8)

        root.addView(text(
            "Выбери виджет, чтобы добавить его на рабочий стол.",
            14f, Color.LTGRAY
        ))

        gap(root, 8)

        val scroll = ScrollView(this)
        val list = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        scroll.addView(list)

        val providers = try {
            manager.installedProviders.sortedBy {
                it.loadLabel(packageManager).toString().lowercase()
            }
        } catch (_: Exception) {
            emptyList()
        }

        if (providers.isEmpty()) {
            list.addView(text(
                "Установленные виджеты не найдены.",
                16f, Color.LTGRAY
            ))
        } else {
            providers.forEach { provider ->
                val label = try {
                    provider.loadLabel(packageManager).toString()
                } catch (_: Exception) {
                    provider.provider.className
                }

                list.addView(button(
                    "$label\n${provider.provider.packageName}"
                ) {
                    addWidgetProvider(provider)
                })

                gap(list, 6)
            }
        }

        root.addView(scroll, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
        ))

        gap(root)

        root.addView(button("Открыть системный список виджетов") {
            pickWidget()
        })

        gap(root)

        root.addView(button("⌂ На главный экран") {
            showHome()
        })

        attachGlobalLongPress(root)
        setContentView(root)
    }

    private fun addWidgetProvider(
        info: android.appwidget.AppWidgetProviderInfo
    ) {
        val id = host.allocateAppWidgetId()
        pendingWidgetId = id

        try {
            if (manager.bindAppWidgetIdIfAllowed(id, info.provider)) {
                configureWidget(id)
            } else {
                val intent = Intent(
                    AppWidgetManager.ACTION_APPWIDGET_BIND
                ).apply {
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
                    putExtra(
                        AppWidgetManager.EXTRA_APPWIDGET_PROVIDER,
                        info.provider
                    )
                }

                startActivityForResult(intent, BIND_WIDGET)
            }
        } catch (e: Exception) {
            host.deleteAppWidgetId(id)
            pendingWidgetId = -1

            Toast.makeText(
                this,
                "Не удалось добавить виджет",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    private fun showSettings() {
        currentScreen = "settings"
        root = makeRoot()
        root.addView(text("Настройки", 26f, accent, true))
        gap(root)

        root.addView(button("Обновить список приложений") {
            showApps()
        })
        gap(root)
        root.addView(button("↻ Проверить обновления") {
            checkUpdates()
        })
        gap(root)

        root.addView(button("Добавить виджет") {
            showHome()
            pickWidget()
        })
        gap(root)

        root.addView(button("О MazLauncher 1.2") {
            showAbout()
        })
        gap(root)

        root.addView(button("Назад") { showHome() })
        attachGlobalLongPress(root)
        setContentView(root)
    }

    private fun showAbout() {
        currentScreen = "about"
        root = makeRoot()
        root.addView(text("MazLauncher 1.2", 27f, accent, true))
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
        root.addView(button("↻ Проверить обновления") {
            checkUpdates()
        })
        gap(root)
        attachGlobalLongPress(root)
        setContentView(root)
    }

    @Deprecated("Deprecated Android back API")
    override fun onBackPressed() {
        showHome()
    }


private fun isNewerVersion(remote: String, current: String): Boolean {
    val remoteParts = remote.removePrefix("v")
        .split(Regex("[^0-9]+"))
        .filter { it.isNotEmpty() }
        .mapNotNull { it.toLongOrNull() }

    val currentParts = current.removePrefix("v")
        .split(Regex("[^0-9]+"))
        .filter { it.isNotEmpty() }
        .mapNotNull { it.toLongOrNull() }

    if (remoteParts.isEmpty() || currentParts.isEmpty()) return false

    for (i in 0 until maxOf(remoteParts.size, currentParts.size)) {
        val r = remoteParts.getOrElse(i) { 0L }
        val c = currentParts.getOrElse(i) { 0L }

        if (r > c) return true
        if (r < c) return false
    }

    return false
}

private fun checkUpdates() {
    Thread {
        try {
            val url = URL("https://api.github.com/repos/glejehej7227/mazlauncher/releases/latest")
            val connection = url.openConnection() as HttpURLConnection
            connection.connectTimeout = 10000
            connection.readTimeout = 10000
            connection.setRequestProperty("Accept", "application/vnd.github+json")

            val response = connection.inputStream.bufferedReader().use { it.readText() }
            connection.disconnect()

            val json = JSONObject(response)
            val tag = json.getString("tag_name")
            val assets = json.getJSONArray("assets")
            var apkUrl = ""

            for (i in 0 until assets.length()) {
                val asset = assets.getJSONObject(i)
                if (asset.getString("name").endsWith(".apk", true)) {
                    apkUrl = asset.getString("browser_download_url")
                    break
                }
            }

            runOnUiThread {
                val current = packageManager.getPackageInfo(packageName, 0).versionName ?: "1.0"
                if (isNewerVersion(tag, current) && apkUrl.isNotEmpty()) {
                    AlertDialog.Builder(this)
                        .setTitle("Доступно обновление $tag")
                        .setMessage("Установлена версия $current")
                        .setPositiveButton("Скачать") { _, _ ->
                            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(apkUrl)))
                        }
                        .setNegativeButton("Позже", null)
                        .show()
                } else {
                    Toast.makeText(this, "Установлена последняя версия", Toast.LENGTH_LONG).show()
                }
            }
        } catch (e: Exception) {
            runOnUiThread {
                Toast.makeText(this, "Ошибка: ${e.message}", Toast.LENGTH_LONG).show()
            }
        }
    }.start()
}

}
