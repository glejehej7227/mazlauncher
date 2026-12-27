from pathlib import Path
from datetime import datetime
import shutil
import sys

ROOT = Path.cwd()
KT = ROOT / "app/src/main/java/com/mazlauncher/MainActivity.kt"
MANIFEST = ROOT / "app/src/main/AndroidManifest.xml"

if not KT.exists() or not MANIFEST.exists():
    sys.exit("Ошибка: запусти скрипт из папки ~/MazLauncher")

s = KT.read_text()
manifest = MANIFEST.read_text()

if "MAZ_PIXEL_WEATHER" in s:
    sys.exit("Изменения уже установлены. Повторно применять их нельзя.")

def require(value, name):
    if value not in s:
        sys.exit("Не найден участок: " + name)

require("        showHome()\n    }", "onCreate")
require("        content.addView(date)\n", "дата на главном экране")
require("    private fun savedIds()", "savedIds()")
require("    private var pendingWidgetId = -1", "pendingWidgetId")
require("    const val CONFIG_WIDGET = 4103", "CONFIG_WIDGET")

backup = KT.with_name(
    KT.name + ".backup-" + datetime.now().strftime("%Y%m%d-%H%M%S")
)
shutil.copy2(KT, backup)
manifest_backup = MANIFEST.with_name(
    MANIFEST.name + ".backup-" + datetime.now().strftime("%Y%m%d-%H%M%S")
)
shutil.copy2(MANIFEST, manifest_backup)

def add_import(name):
    global s
    if name not in s:
        s = s.replace("package com.mazlauncher\n",
                      "package com.mazlauncher\n" + name + "\n", 1)

for imp in [
    "import android.Manifest",
    "import android.content.pm.PackageManager",
    "import android.location.Location",
    "import android.location.LocationListener",
    "import android.location.LocationManager",
    "import android.os.Looper",
]:
    add_import(imp)

s = s.replace(
    "    const val CONFIG_WIDGET = 4103",
    "    const val CONFIG_WIDGET = 4103\n"
    "    const val WEATHER_PERMISSION_REQUEST = 5201"
)

s = s.replace(
    "    private var pendingWidgetId = -1",
    "    private var pendingWidgetId = -1\n"
    "    private lateinit var weatherText: TextView"
)

s = s.replace(
    "        showHome()\n    }",
    "        showHome()\n"
    "        requestWeatherLocation()\n"
    "    }",
    1
)

weather_card = '''
        // MAZ_PIXEL_WEATHER
        weatherText = text("Погода: определяем местоположение...", 15f)
        weatherText.gravity = Gravity.CENTER
        weatherText.setPadding(dp(16), dp(18), dp(16), dp(18))
        weatherText.background = rounded(panel)
        content.addView(weatherText, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(82)
        ))
        gap(content, 18)
'''

s = s.replace("        content.addView(date)\n",
              "        content.addView(date)\n" + weather_card, 1)

methods = r'''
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
                requestWeatherLocation()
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

'''

s = s.replace("    private fun savedIds()", methods + "    private fun savedIds()", 1)

permissions = [
    '    <uses-permission android:name="android.permission.ACCESS_COARSE_LOCATION"/>',
    '    <uses-permission android:name="android.permission.ACCESS_FINE_LOCATION"/>'
]

for permission in permissions:
    if permission.strip() not in manifest:
        manifest = manifest.replace(
            "    <uses-permission android:name=",
            permission + "\n    <uses-permission android:name=",
            1
        )

KT.write_text(s)
MANIFEST.write_text(manifest)

print("ГОТОВО!")
print("Pixel-подобная карточка погоды добавлена.")
print("Добавлен запрос геолокации.")
print("Добавлено получение погоды Open-Meteo.")
print("Резервная копия Kotlin:", backup.name)
print("Резервная копия Manifest:", manifest_backup.name)
