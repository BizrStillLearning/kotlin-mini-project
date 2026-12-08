import model.Transaction
import model.TransactionType
import service.ExpenseService
import storage.JsonStorage
import java.text.NumberFormat
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeParseException
import java.util.Locale

private val currencyFormatter = NumberFormat.getCurrencyInstance(Locale.forLanguageTag("id-ID"))

fun main() {
    val service = ExpenseService(JsonStorage())

    while (true) {
        println("\n==========================================")
        println("        EXPENSE TRACKER CLI v2.0          ")
        println("==========================================")
        println("1. Tambah Pemasukan")
        println("2. Tambah Pengeluaran")
        println("3. Lihat Semua Transaksi")
        println("4. Filter & Cari Transaksi")
        println("5. Edit Transaksi")
        println("6. Hapus Transaksi")
        println("7. Ringkasan Bulanan & Grafik Kategori")
        println("8. Atur Anggaran (Budget) Bulanan")
        println("9. Ekspor Laporan ke CSV")
        println("0. Keluar")
        print("Pilih menu (0-9): ")

        when (readln().trim()) {
            "1" -> handleAdd(service, TransactionType.INCOME)
            "2" -> handleAdd(service, TransactionType.EXPENSE)
            "3" -> printTransactions(service.getAllTransactions(), "Semua Transaksi")
            "4" -> handleFilter(service)
            "5" -> handleEdit(service)
            "6" -> handleDelete(service)
            "7" -> handleSummary(service)
            "8" -> handleSetBudget(service)
            "9" -> handleExportCsv(service)
            "0" -> {
                println("Semua perubahan tersimpan. Sampai jumpa!")
                return
            }
            else -> println("Pilihan tidak valid. Masukkan angka 0 sampai 9.")
        }
    }
}

private fun handleAdd(service: ExpenseService, type: TransactionType) {
    val label = if (type == TransactionType.INCOME) "Pemasukan" else "Pengeluaran"
    println("\n--- Tambah $label ---")

    print("Deskripsi: ")
    val title = readln().trim().ifEmpty { "Tanpa Keterangan" }

    print("Nominal (Rp): ")
    val amount = readln().trim().toDoubleOrNull()
    if (amount == null || amount <= 0) {
        println("Nominal harus lebih dari 0. Transaksi dibatalkan.")
        return
    }

    print("Kategori (misal: Gaji, Makan, Tagihan, Hiburan): ")
    val category = readln().trim().ifEmpty { "Umum" }

    val today = LocalDate.now().toString()
    print("Tanggal (YYYY-MM-DD) [Enter untuk $today]: ")
    val dateInput = readln().trim()
    val validDate = if (dateInput.isEmpty()) {
        today
    } else {
        parseValidDate(dateInput) ?: run {
            println("Format tanggal salah. Gunakan YYYY-MM-DD (contoh: 2026-12-09).")
            return
        }
    }

    val created = service.addTransaction(title, amount, category, type, validDate)
    println("$label berhasil dicatat dengan ID #${created.id}.")
}

private fun handleFilter(service: ExpenseService) {
    println("\n--- Filter & Cari Transaksi (Tekan Enter untuk melewati kriteria) ---")
    print("Bulan (format YYYY-MM, misal 2026-12): ")
    val month = readln().trim().ifEmpty { null }

    print("Kategori: ")
    val category = readln().trim().ifEmpty { null }

    print("Kata kunci deskripsi: ")
    val keyword = readln().trim().ifEmpty { null }

    val results = service.filterTransactions(month, category, keyword)
    printTransactions(results, "Hasil Filter")
}

private fun handleEdit(service: ExpenseService) {
    print("\nMasukkan ID transaksi yang ingin diubah: ")
    val id = readln().trim().toIntOrNull() ?: run {
        println("ID harus berupa angka.")
        return
    }

    val existing = service.findById(id) ?: run {
        println("Transaksi #$id tidak ditemukan.")
        return
    }

    println("Mengubah transaksi: [${existing.date}] ${existing.title} (${currencyFormatter.format(existing.amount)})")
    println("(Tekan Enter jika tidak ingin mengubah bagian tersebut)")

    print("Deskripsi baru [${existing.title}]: ")
    val newTitle = readln().trim().takeIf { it.isNotEmpty() }

    print("Nominal baru [${existing.amount.toLong()}]: ")
    val amountStr = readln().trim()
    val newAmount = if (amountStr.isEmpty()) {
        null
    } else {
        amountStr.toDoubleOrNull()?.takeIf { it > 0 } ?: run {
            println("Nominal tidak valid. Perubahan dibatalkan.")
            return
        }
    }

    print("Kategori baru [${existing.category}]: ")
    val newCategory = readln().trim().takeIf { it.isNotEmpty() }

    print("Tanggal baru [${existing.date}]: ")
    val dateStr = readln().trim()
    val newDate = if (dateStr.isEmpty()) {
        null
    } else {
        parseValidDate(dateStr) ?: run {
            println("Format tanggal salah. Perubahan dibatalkan.")
            return
        }
    }

    if (service.editTransaction(id, newTitle, newAmount, newCategory, newDate)) {
        println("Transaksi #$id berhasil diperbarui.")
    }
}

private fun handleDelete(service: ExpenseService) {
    print("\nMasukkan ID transaksi yang ingin dihapus: ")
    val id = readln().trim().toIntOrNull() ?: run {
        println("ID harus berupa angka.")
        return
    }

    if (service.deleteTransaction(id)) {
        println("Transaksi #$id berhasil dihapus.")
    } else {
        println("Transaksi #$id tidak ditemukan.")
    }
}

private fun handleSetBudget(service: ExpenseService) {
    print("\nMasukkan target batas pengeluaran bulanan (Rp, atau 0 untuk menonaktifkan): ")
    val budget = readln().trim().toDoubleOrNull()
    if (budget == null || budget < 0) {
        println("Nominal anggaran tidak valid.")
        return
    }

    service.setMonthlyBudget(budget)
    if (budget == 0.0) {
        println("Batas anggaran bulanan dinonaktifkan.")
    } else {
        println("Anggaran bulanan diatur ke ${currencyFormatter.format(budget)}.")
    }
}

private fun handleSummary(service: ExpenseService) {
    val currentMonth = YearMonth.now().toString()
    print("\nMasukkan bulan ringkasan (YYYY-MM) [Enter untuk $currentMonth]: ")
    val targetMonth = readln().trim().ifEmpty { currentMonth }

    val summary = service.getMonthlySummary(targetMonth)

    println("\n--- Ringkasan Keuangan ($targetMonth) ---")
    println("Total Pemasukan   : ${currencyFormatter.format(summary.totalIncome)}")
    println("Total Pengeluaran : ${currencyFormatter.format(summary.totalExpense)}")
    println("Selisih / Saldo   : ${currencyFormatter.format(summary.balance)}")

    if (summary.monthlyBudget > 0) {
        val ratio = summary.totalExpense / summary.monthlyBudget
        val percent = (ratio * 100).toInt()
        val bar = renderProgressBar(ratio, width = 20)
        println("Anggaran Bulanan  : ${currencyFormatter.format(summary.monthlyBudget)}")
        println("Status Anggaran   : [$bar] $percent% terpakai")

        when {
            ratio >= 1.0 -> println("PERINGATAN: Pengeluaran bulan ini sudah melampaui batas anggaran!")
            ratio >= 0.8 -> println("PERHATIAN: Pengeluaran sudah mencapai 80% lebih dari anggaran.")
        }
    }

    if (summary.expenseByCategory.isNotEmpty()) {
        println("\nDistribusi Pengeluaran per Kategori:")
        summary.expenseByCategory.forEach { (category, total) ->
            val share = if (summary.totalExpense > 0) total / summary.totalExpense else 0.0
            val bar = renderProgressBar(share, width = 15)
            val pct = (share * 100).toInt()
            println(String.format("%-14s [%s] %3d%% (%s)", category, bar, pct, currencyFormatter.format(total)))
        }
    }
}

private fun handleExportCsv(service: ExpenseService) {
    val defaultName = "laporan_keuangan_${LocalDate.now()}.csv"
    print("\nNama file CSV [Enter untuk $defaultName]: ")
    val fileName = readln().trim().ifEmpty { defaultName }.let {
        if (it.endsWith(".csv")) it else "$it.csv"
    }

    val exportedFile = service.exportCsv(fileName)
    println("Laporan berhasil diekspor ke: ${exportedFile.absolutePath}")
}

private fun printTransactions(transactions: List<Transaction>, headerTitle: String) {
    println("\n--- $headerTitle (${transactions.size} data) ---")
    if (transactions.isEmpty()) {
        println("Tidak ada transaksi yang sesuai.")
        return
    }

    transactions.forEach { tx ->
        val sign = if (tx.type == TransactionType.INCOME) "+" else "-"
        println("[#${tx.id}] ${tx.date} | ${tx.category} | ${tx.title} : $sign${currencyFormatter.format(tx.amount)}")
    }
}

private fun renderProgressBar(ratio: Double, width: Int): String {
    val clamped = ratio.coerceIn(0.0, 1.0)
    val filled = (clamped * width).toInt()
    return "█".repeat(filled) + "░".repeat(width - filled)
}

private fun parseValidDate(input: String): String? {
    return try {
        LocalDate.parse(input).toString()
    } catch (_: DateTimeParseException) {
        null
    }
}
