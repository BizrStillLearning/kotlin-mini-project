package service

import model.TransactionType
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.io.TempDir
import storage.JsonStorage
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ExpenseServiceTest {

    @TempDir
    lateinit var tempDir: Path

    private lateinit var storage: JsonStorage
    private lateinit var service: ExpenseService

    @BeforeEach
    fun setUp() {
        val statePath = tempDir.resolve("test_tracker_data.json").toString()
        val legacyPath = tempDir.resolve("test_transactions.json").toString()
        storage = JsonStorage(stateFilePath = statePath, legacyFilePath = legacyPath)
        service = ExpenseService(storage)
    }

    @Test
    fun `addTransaction menambah transaksi dengan ID berurutan dan mengurutkan berdasarkan tanggal terbaru`() {
        val tx1 = service.addTransaction("Makan Siang", 35000.0, "Makan", TransactionType.EXPENSE, "2026-12-01")
        val tx2 = service.addTransaction("Gaji Bulanan", 8000000.0, "Gaji", TransactionType.INCOME, "2026-12-05")
        val tx3 = service.addTransaction("Kopi", 25000.0, "Makan", TransactionType.EXPENSE, "2026-12-03")

        assertEquals(1, tx1.id)
        assertEquals(2, tx2.id)
        assertEquals(3, tx3.id)

        val all = service.getAllTransactions()
        assertEquals(3, all.size)
        // Harus terurut dari tanggal terbaru (2026-12-05 -> 2026-12-03 -> 2026-12-01)
        assertEquals(listOf(2, 3, 1), all.map { it.id })
    }

    @Test
    fun `findById mengembalikan transaksi yang sesuai atau null jika tidak ditemukan`() {
        service.addTransaction("Beli Buku", 120000.0, "Edukasi", TransactionType.EXPENSE, "2026-12-09")

        val found = service.findById(1)
        assertNotNull(found)
        assertEquals("Beli Buku", found.title)

        val notFound = service.findById(99)
        assertNull(notFound)
    }

    @Test
    fun `editTransaction memperbarui sebagian field tanpa mengubah field yang null`() {
        service.addTransaction("Nasi Goreng", 20000.0, "Makan", TransactionType.EXPENSE, "2026-12-08")

        val updatedSuccess = service.editTransaction(
            id = 1,
            newTitle = "Nasi Goreng Spesial",
            newAmount = 28000.0,
            newCategory = null, // tetap "Makan"
            newDate = null      // tetap "2026-12-08"
        )

        assertTrue(updatedSuccess)

        val updatedTx = service.findById(1)
        assertNotNull(updatedTx)
        assertEquals("Nasi Goreng Spesial", updatedTx.title)
        assertEquals(28000.0, updatedTx.amount)
        assertEquals("Makan", updatedTx.category)
        assertEquals("2026-12-08", updatedTx.date)
    }

    @Test
    fun `editTransaction mengembalikan false jika ID tidak ditemukan`() {
        val result = service.editTransaction(
            id = 404,
            newTitle = "Tidak Ada",
            newAmount = 10000.0,
            newCategory = "Umum",
            newDate = "2026-12-09"
        )

        assertFalse(result)
    }

    @Test
    fun `deleteTransaction menghapus data yang ada dan mengembalikan false jika ID tidak ada`() {
        service.addTransaction("Internet", 350000.0, "Tagihan", TransactionType.EXPENSE, "2026-12-02")
        service.addTransaction("Listrik", 500000.0, "Tagihan", TransactionType.EXPENSE, "2026-12-04")

        assertTrue(service.deleteTransaction(1))
        assertEquals(1, service.getAllTransactions().size)
        assertNull(service.findById(1))

        assertFalse(service.deleteTransaction(1))
    }

    @Test
    fun `filterTransactions menyaring berdasarkan bulan, kategori, dan kata kunci secara case-insensitive`() {
        service.addTransaction("Tiket Kereta Bandung", 150000.0, "Transport", TransactionType.EXPENSE, "2026-11-20")
        service.addTransaction("Grab ke Kantor", 45000.0, "Transport", TransactionType.EXPENSE, "2026-12-02")
        service.addTransaction("Makan Malam Kantor", 75000.0, "Makan", TransactionType.EXPENSE, "2026-12-03")

        val byMonth = service.filterTransactions(yearMonth = "2026-12")
        assertEquals(2, byMonth.size)

        val byCategory = service.filterTransactions(category = "transport")
        assertEquals(2, byCategory.size)

        val byKeyword = service.filterTransactions(keyword = "kantor")
        assertEquals(2, byKeyword.size)

        val combined = service.filterTransactions(
            yearMonth = "2026-12",
            category = "TRANSPORT",
            keyword = "grab"
        )
        assertEquals(1, combined.size)
        assertEquals("Grab ke Kantor", combined.first().title)
    }

    @Test
    fun `setMonthlyBudget dan getMonthlySummary menghitung saldo serta distribusi kategori dengan akurat`() {
        service.setMonthlyBudget(2000000.0)

        // Transaksi bulan Desember 2026
        service.addTransaction("Gaji", 5000000.0, "Gaji", TransactionType.INCOME, "2026-12-01")
        service.addTransaction("Belanja Bulanan", 600000.0, "Belanja", TransactionType.EXPENSE, "2026-12-05")
        service.addTransaction("Makan Siang", 150000.0, "Makan", TransactionType.EXPENSE, "2026-12-06")
        service.addTransaction("Makan Malam", 250000.0, "Makan", TransactionType.EXPENSE, "2026-12-07")

        // Transaksi bulan lain (tidak boleh ikut terhitung di Desember)
        service.addTransaction("Bonus November", 1000000.0, "Bonus", TransactionType.INCOME, "2026-11-28")

        val summary = service.getMonthlySummary("2026-12")

        assertEquals("2026-12", summary.yearMonth)
        assertEquals(5000000.0, summary.totalIncome)
        assertEquals(1000000.0, summary.totalExpense)
        assertEquals(4000000.0, summary.balance)
        assertEquals(2000000.0, summary.monthlyBudget)

        // Kategori diurutkan dari pengeluaran terbesar (Belanja: 600rb, Makan: 400rb)
        val categories = summary.expenseByCategory.keys.toList()
        assertEquals(listOf("Belanja", "Makan"), categories)
        assertEquals(600000.0, summary.expenseByCategory["Belanja"])
        assertEquals(400000.0, summary.expenseByCategory["Makan"])
    }

    @Test
    fun `exportCsv menghasilkan file CSV dengan format dan escaping tanda kutip yang benar`() {
        service.addTransaction("Buku \"Clean Code\"", 250000.0, "Edukasi", TransactionType.EXPENSE, "2026-12-09")

        val csvPath = tempDir.resolve("laporan_test.csv").toString()
        val exportedFile = service.exportCsv(csvPath)

        assertTrue(exportedFile.exists())
        val lines = exportedFile.readLines()
        assertEquals(2, lines.size)
        assertEquals("ID,Tanggal,Tipe,Kategori,Deskripsi,Nominal", lines[0])
        assertEquals("1,2026-12-09,EXPENSE,\"Edukasi\",\"Buku \"\"Clean Code\"\"\",250000.0", lines[1])
    }

    @Test
    fun `data transaksi dan anggaran tetap tersimpan saat ExpenseService dimuat ulang`() {
        service.setMonthlyBudget(3000000.0)
        service.addTransaction("Freelance", 1500000.0, "Kerja", TransactionType.INCOME, "2026-12-09")

        val reloadedService = ExpenseService(storage)
        val summary = reloadedService.getMonthlySummary("2026-12")

        assertEquals(1, reloadedService.getAllTransactions().size)
        assertEquals(1500000.0, summary.totalIncome)
        assertEquals(3000000.0, summary.monthlyBudget)
    }
}