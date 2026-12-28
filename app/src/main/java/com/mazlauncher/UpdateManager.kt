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

    private const val GITHUB_API =
        "https://api.github.com/repos/Glejehej7227/MazLauncher/releases/latest"

    private fun compareVersions(a: String, b: String): Int? {
        val regex = Regex("^v?(\\d+(?:\\.\\d+)*)$")
        val ma = regex.matchEntire(a.trim()) ?: return null
        val mb = regex.matchEntire(b.trim()) ?: return null

        val va = ma.groupValues[1].split(".").map { it.toInt() }
        val vb = mb.groupValues[1].split(".").map { it.toInt() }

        for (i in 0 until maxOf(va.size, vb.size)) {
            val x = va.getOrElse(i) { 0 }
            val y = vb.getOrElse(i) { 0 }
            if (x != y) return x.compareTo(y)
        }
        return 0
    }

    fun check(activity: Activity) {
        thread {
            var connection: HttpURLConnection? = null

            try {
                connection = URL(GITHUB_API)
                    .openConnection() as HttpURLConnection

                connection.requestMethod = "GET"
                connection.connectTimeout = 10000
                connection.readTimeout = 10000
                connection.setRequestProperty(
                    "Accept",
                    "application/vnd.github+json"
                )

                val code = connection.responseCode

                if (code != 200) {
                    throw Exception("GitHub HTTP $code")
                }

                val response = connection.inputStream
                    .bufferedReader()
                    .use { it.readText() }

                val release = JSONObject(response)
                val version = release.getString("tag_name")
                val description = release.optString(
                    "body",
                    "Нет описания"
                )
                val page = release.getString("html_url")

                val installed = activity.packageManager
                    .getPackageInfo(activity.packageName, 0)
                    .versionName ?: throw Exception("Версия приложения неизвестна")

                val comparison = compareVersions(version, installed)

                activity.runOnUiThread {
                    when {
                        comparison == null -> {
                            Toast.makeText(
                                activity,
                                "Не удалось сравнить версии: $version",
                                Toast.LENGTH_LONG
                            ).show()
                        }

                        comparison > 0 -> {
                            showUpdate(
                                activity,
                                version,
                                description,
                                page
                            )
                        }

                        else -> {
                            Toast.makeText(
                                activity,
                                "Установлена последняя версия ($installed)",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    }
                }

            } catch (e: Exception) {
                activity.runOnUiThread {
                    Toast.makeText(
                        activity,
                        "Не удалось проверить обновления: ${e.message}",
                        Toast.LENGTH_LONG
                    ).show()
                }
            } finally {
                connection?.disconnect()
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
