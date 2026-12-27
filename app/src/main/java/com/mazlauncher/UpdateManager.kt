package com.mazlauncher

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import kotlin.concurrent.thread

object UpdateManager {

    private const val CURRENT_VERSION = "1.0"

    // Замени на адрес своего GitHub-репозитория
    private const val GITHUB_API =
        "https://api.github.com/repos/Glejehej7227/MazLauncher/releases/latest"

    fun check(activity: Activity) {
        thread {
            try {
                val connection =
                    URL(GITHUB_API).openConnection() as HttpURLConnection

                connection.requestMethod = "GET"
                connection.connectTimeout = 10000
                connection.readTimeout = 10000
                connection.setRequestProperty(
                    "Accept",
                    "application/vnd.github+json"
                )

                val response = connection.inputStream
                    .bufferedReader()
                    .use { it.readText() }

                connection.disconnect()

                val release = JSONObject(response)
                val version = release.getString("tag_name")
                val description = release.optString("body", "Нет описания")
                val page = release.getString("html_url")

                activity.runOnUiThread {
                    if (version.removePrefix("v") != CURRENT_VERSION) {
                        showUpdate(
                            activity,
                            version,
                            description,
                            page
                        )
                    } else {
                        Toast.makeText(
                            activity,
                            "Установлена последняя версия",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }
            } catch (e: Exception) {
                activity.runOnUiThread {
                    Toast.makeText(
                        activity,
                        "Не удалось проверить обновления",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        }
    }

    private fun showUpdate(
        activity: Activity,
        version: String,
        description: String,
        page: String
    ) {
        android.app.AlertDialog.Builder(activity)
            .setTitle("Доступно обновление $version")
            .setMessage(description.take(2000))
            .setPositiveButton("Скачать") { _, _ ->
                activity.startActivity(
                    Intent(Intent.ACTION_VIEW, Uri.parse(page))
                )
            }
            .setNegativeButton("Позже", null)
            .show()
    }
}
