package service

import model.MonthlySummary
import model.TrackerState
import model.Transaction
import model.TransactionType
import storage.JsonStorage
import java.io.File
import java.time.YearMonth

class ExpenseService(private val storage: JsonStorage) {
    private var state: TrackerState = storage.loadState()

    fun getAllTransactions(): List<Transaction> =
        state.transactions.sortedByDescending { it.date }

    fun findById(id: Int): Transaction? =
        state.transactions.find { it.id == id }

    fun addTransaction(
        title: String,
        amount: Double,
        category: String,
        type: TransactionType,
        date: String
    ): Transaction {
        val nextId = (state.transactions.maxOfOrNull { it.id } ?: 0) + 1
        val newTx = Transaction(
            id = nextId,
            title = title,
            amount = amount,
            category = category,
            type = type,
            date = date
        )
        state = state.copy(transactions = state.transactions + newTx)
        storage.saveState(state)
        return newTx
    }

    fun editTransaction(
        id: Int,
        newTitle: String?,
        newAmount: Double?,
        newCategory: String?,
        newDate: String?
    ): Boolean {
        val existing = findById(id) ?: return false
        val updated = existing.copy(
            title = newTitle ?: existing.title,
            amount = newAmount ?: existing.amount,
            category = newCategory ?: existing.category,
            date = newDate ?: existing.date
        )
        val updatedList = state.transactions.map { if (it.id == id) updated else it }
        state = state.copy(transactions = updatedList)
        storage.saveState(state)
        return true
    }

    fun deleteTransaction(id: Int): Boolean {
        val updatedList = state.transactions.filterNot { it.id == id }
        if (updatedList.size == state.transactions.size) return false

        state = state.copy(transactions = updatedList)
        storage.saveState(state)
        return true
    }

    fun setMonthlyBudget(amount: Double) {
        state = state.copy(monthlyBudget = amount)
        storage.saveState(state)
    }

    fun filterTransactions(
        yearMonth: String? = null,
        category: String? = null,
        keyword: String? = null
    ): List<Transaction> {
        return getAllTransactions().filter { tx ->
            val matchMonth = yearMonth.isNullOrBlank() || tx.date.startsWith(yearMonth)
            val matchCategory = category.isNullOrBlank() || tx.category.equals(category, ignoreCase = true)
            val matchKeyword = keyword.isNullOrBlank() || tx.title.contains(keyword, ignoreCase = true)
            matchMonth && matchCategory && matchKeyword
        }
    }

    fun getMonthlySummary(yearMonth: String = YearMonth.now().toString()): MonthlySummary {
        val monthlyTx = state.transactions.filter { it.date.startsWith(yearMonth) }

        val income = monthlyTx
            .filter { it.type == TransactionType.INCOME }
            .sumOf { it.amount }

        val expense = monthlyTx
            .filter { it.type == TransactionType.EXPENSE }
            .sumOf { it.amount }

        val byCategory = monthlyTx
            .filter { it.type == TransactionType.EXPENSE }
            .groupBy { it.category }
            .mapValues { (_, items) -> items.sumOf { it.amount } }
            .toList()
            .sortedByDescending { (_, total) -> total }
            .toMap()

        return MonthlySummary(
            yearMonth = yearMonth,
            totalIncome = income,
            totalExpense = expense,
            balance = income - expense,
            monthlyBudget = state.monthlyBudget,
            expenseByCategory = byCategory
        )
    }

    fun exportCsv(fileName: String): File =
        storage.exportToCsv(getAllTransactions(), fileName)
}