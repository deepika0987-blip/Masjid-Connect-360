package com.example.reports

import android.content.Context
import com.example.model.ExportedReportLog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

class ExportHistoryStore(context: Context) {
    private val historyFile = File(context.applicationContext.filesDir, "export_history.json")

    suspend fun loadHistory(): List<ExportedReportLog> = withContext(Dispatchers.IO) {
        if (!historyFile.exists()) return@withContext emptyList()
        runCatching {
            val raw = historyFile.readText(Charsets.UTF_8)
            if (raw.isBlank()) return@runCatching emptyList()
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    val id = obj.optString("id")
                    val fileName = obj.optString("fileName")
                    if (id.isBlank() || fileName.isBlank()) continue
                    add(
                        ExportedReportLog(
                            id = id,
                            fileName = fileName,
                            formatLabel = obj.optString("formatLabel", "PDF"),
                            mimeType = obj.optString("mimeType", "application/pdf"),
                            masjidId = obj.optString("masjidId", ""),
                            scopeTitle = obj.optString("scopeTitle", ""),
                            monthKey = obj.optString("monthKey", ""),
                            isConsolidated = obj.optBoolean("isConsolidated", false),
                            exportedByName = obj.optString("exportedByName", "Admin"),
                            exportedByRole = obj.optString("exportedByRole", "Administrator"),
                            exportedAt = obj.optString("exportedAt", ""),
                            fileSizeBytes = obj.optLong("fileSizeBytes", 0L),
                            uriString = obj.optString("uriString", ""),
                            localFilePath = obj.optString("localFilePath", "")
                        )
                    )
                }
            }
        }.getOrElse { emptyList() }
    }

    suspend fun saveHistory(logs: List<ExportedReportLog>) = withContext(Dispatchers.IO) {
        runCatching {
            val array = JSONArray()
            logs.take(150).forEach { log ->
                array.put(
                    JSONObject().apply {
                        put("id", log.id)
                        put("fileName", log.fileName)
                        put("formatLabel", log.formatLabel)
                        put("mimeType", log.mimeType)
                        put("masjidId", log.masjidId)
                        put("scopeTitle", log.scopeTitle)
                        put("monthKey", log.monthKey)
                        put("isConsolidated", log.isConsolidated)
                        put("exportedByName", log.exportedByName)
                        put("exportedByRole", log.exportedByRole)
                        put("exportedAt", log.exportedAt)
                        put("fileSizeBytes", log.fileSizeBytes)
                        put("uriString", log.uriString)
                        put("localFilePath", log.localFilePath)
                    }
                )
            }
            historyFile.writeText(array.toString(), Charsets.UTF_8)
        }
    }

    suspend fun clearHistory() = withContext(Dispatchers.IO) {
        runCatching {
            if (historyFile.exists()) historyFile.delete()
        }
    }
}
