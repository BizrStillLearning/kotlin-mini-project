package model

import kotlinx.serialization.Serializable

@Serializable
enum class TransactionType {
    INCOME,
    EXPENSE
}

@Serializable
data class Transaction(
    val id: Int,
    val title: String,
    val amount: Double,
    val category: String,
    val type: TransactionType,
    val date: String 
)

@Serializable
data class TrackerState(
    val monthlyBudget: Double = 0.0,
    val transactions: List<Transaction> = emptyList()
)

data class MonthlySummary(
    val yearMonth: String,
    val totalIncome: Double,
    val totalExpense: Double,
    val balance: Double,
    val monthlyBudget: Double,
    val expenseByCategory: Map<String, Double>
)