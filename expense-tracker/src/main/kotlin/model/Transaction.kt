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