from pathlib import Path
import re
import shutil
import sys

file = Path("app/src/main/java/com/mazlauncher/MainActivity.kt")
manifest = Path("app/src/main/AndroidManifest.xml")

if not file.exists():
    sys.exit("MainActivity.kt не найден")

code = file.read_text(encoding="utf-8")

if "private fun checkUpdates()" in code:
    sys.exit("Проверка обновлений уже добавлена")

backup = file.with_suffix(".kt.backup")
shutil.copy2(file, backup)

imports = [
    "import android.app.AlertDialog",
    "import android.net.Uri",
    "import java.net.URL",
    "import java.net.HttpURLConnection",
    "import org.json.JSONObject"
]

for item in imports:
    if item not in code:
        code = code.replace(
            "package com.mazlauncher",
            "package com.mazlauncher\n" + item,
            1
        )

function = r'''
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
                if (tag.removePrefix("v") != current.removePrefix("v") && apkUrl.isNotEmpty()) {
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
'''

# Добавляем кнопку перед setContentView внутри showAbout
start = code.find("private fun showAbout()")
if start == -1:
    sys.exit("Не найдена функция showAbout")

end = code.find("\n    }", start)
if end == -1:
    sys.exit("Не удалось определить конец showAbout")

section = code[start:end]

if "setContentView(root)" not in section:
    sys.exit("Не найден setContentView(root) внутри showAbout")

section = section.replace(
    "setContentView(root)",
    '''root.addView(button("↻ Проверить обновления") {
            checkUpdates()
        })
        gap(root)
        setContentView(root)'''
)

code = code[:start] + section + code[end:]

# Добавляем функцию перед последней скобкой класса
pos = code.rfind("}")
code = code[:pos] + function + "\n" + code[pos:]

file.write_text(code, encoding="utf-8")

if manifest.exists():
    xml = manifest.read_text(encoding="utf-8")
    if "android.permission.INTERNET" not in xml:
        xml = xml.replace(
            "<application",
            '<uses-permission android:name="android.permission.INTERNET"/>\n\n    <application',
            1
        )
        manifest.write_text(xml, encoding="utf-8")

print("Изменения внесены!")
print("Резервная копия:", backup)
