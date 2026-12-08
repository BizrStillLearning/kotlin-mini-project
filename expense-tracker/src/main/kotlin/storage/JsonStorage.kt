package storage

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import model.TrackerState
import model.Transaction
import java.io.File

class JsonStorage(
    private val stateFilePath: String = "tracker_data.json",
    private val legacyFilePath: String = "transactions.json"
) {
    private val stateFile = File(stateFilePath)
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun loadState(): TrackerState {
        val legacyFile = File(legacyFilePath)
        if (!stateFile.exists() && legacyFile.exists()) {
            return try {
                val oldList = json.decodeFromString<List<Transaction>>(legacyFile.readText())
                val migrated = TrackerState(transactions = oldList)
                saveState(migrated)
                migrated
            } catch (_: Exception) {
                TrackerState()
            }
        }

        if (!stateFile.exists()) return TrackerState()
        val content = stateFile.readText()
        if (content.isBlank()) return TrackerState()

        return try {
            json.decodeFromString<TrackerState>(content)
        } catch (e: Exception) {
            println("Gagal memuat data: ${e.message}")
            TrackerState()
        }
    }

    fun saveState(state: TrackerState) {
        stateFile.writeText(json.encodeToString(state))
    }

    fun exportToCsv(transactions: List<Transaction>, outputFileName: String): File {
        val file = File(outputFileName)
        val header = "ID,Tanggal,Tipe,Kategori,Deskripsi,Nominal"
        val rows = transactions.map { tx ->
            val safeTitle = "\"${tx.title.replace("\"", "\"\"")}\""
            val safeCategory = "\"${tx.category.replace("\"", "\"\"")}\""
            "${tx.id},${tx.date},${tx.type},$safeCategory,$safeTitle,${tx.amount}"
        }
        file.writeText((listOf(header) + rows).joinToString("\n"))
        return file
    }
}