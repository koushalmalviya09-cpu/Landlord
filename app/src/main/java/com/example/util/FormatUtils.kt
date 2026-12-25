package com.example.util

import com.example.data.LedgerTransaction
import com.example.data.PaymentStatus
import com.example.data.TransactionKind
import java.text.NumberFormat
import java.util.Locale

object FormatUtils {
    private val currencyFormat: NumberFormat = NumberFormat.getCurrencyInstance(Locale.US)
    private val currencyWholeFormat: NumberFormat = NumberFormat.getCurrencyInstance(Locale.US).apply {
        maximumFractionDigits = 0
    }

    fun money(amount: Double): String = currencyFormat.format(amount)

    fun moneyWhole(amount: Double): String = currencyWholeFormat.format(amount)

    fun escapeCsv(value: String): String {
        val cleaned = value.replace("\"", "\"\"")
        return "\"$cleaned\""
    }

    fun buildTaxReportCsv(year: String, transactions: List<LedgerTransaction>): String {
        val filtered = if (year == "All") transactions else transactions.filter { it.dateIso.startsWith(year) }
        val incomeTotal = filtered
            .filter { it.kind == TransactionKind.INCOME.name && it.status == PaymentStatus.PAID.name }
            .sumOf { it.amount }
        val expenseTotal = filtered
            .filter { it.kind == TransactionKind.EXPENSE.name }
            .sumOf { it.amount }
        val deductibleTotal = filtered
            .filter { it.kind == TransactionKind.EXPENSE.name && it.taxDeductible }
            .sumOf { it.amount }
        val netCashFlow = incomeTotal - expenseTotal

        val sb = StringBuilder()
        sb.appendLine("KEYSTONE RENTAL PROPERTY TAX REPORT (SCHEDULE E SUMMARY)")
        sb.appendLine("Tax Period,${escapeCsv(year)}")
        sb.appendLine("Gross Rental Income (Paid),${String.format(Locale.US, "%.2f", incomeTotal)}")
        sb.appendLine("Total Expenses,${String.format(Locale.US, "%.2f", expenseTotal)}")
        sb.appendLine("Tax-Deductible Expenses,${String.format(Locale.US, "%.2f", deductibleTotal)}")
        sb.appendLine("Net Operating Income,${String.format(Locale.US, "%.2f", netCashFlow)}")
        sb.appendLine()
        sb.appendLine("EXPENSE BREAKDOWN BY CATEGORY")
        sb.appendLine("Category,Total Amount")
        filtered
            .filter { it.kind == TransactionKind.EXPENSE.name }
            .groupBy { it.category }
            .forEach { (cat, list) ->
                sb.appendLine("${escapeCsv(cat)},${String.format(Locale.US, "%.2f", list.sumOf { it.amount })}")
            }
        sb.appendLine()
        sb.appendLine("ITEMIZED TRANSACTION LEDGER")
        sb.appendLine("Date,Receipt #,Type,Category,Property,Unit,Tenant,Title,Method,Check #,Status,Tax Deductible,Amount")
        filtered.sortedByDescending { it.dateIso }.forEach { tx ->
            sb.appendLine(
                listOf(
                    escapeCsv(tx.dateIso),
                    escapeCsv(tx.receiptNumber),
                    escapeCsv(tx.kind),
                    escapeCsv(tx.category),
                    escapeCsv(tx.propertyName),
                    escapeCsv(tx.unitNumber),
                    escapeCsv(tx.tenantName),
                    escapeCsv(tx.title),
                    escapeCsv(tx.paymentMethod),
                    escapeCsv(tx.checkNumber),
                    escapeCsv(tx.status),
                    escapeCsv(if (tx.taxDeductible) "YES" else "NO"),
                    String.format(Locale.US, "%.2f", tx.amount),
                ).joinToString(",")
            )
        }
        return sb.toString()
    }

    fun buildReceiptText(tx: LedgerTransaction): String = buildString {
        appendLine("KEYSTONE OFFICIAL PAYMENT RECEIPT")
        appendLine("Receipt #: ${tx.receiptNumber}")
        appendLine("Status: ${tx.status}")
        appendLine("Date: ${tx.dateIso}")
        appendLine("--------------------------------")
        appendLine("Description: ${tx.title}")
        if (tx.propertyName.isNotBlank()) appendLine("Property: ${tx.propertyName} ${if (tx.unitNumber.isNotBlank()) "Unit ${tx.unitNumber}" else ""}")
        if (tx.tenantName.isNotBlank()) appendLine("Tenant: ${tx.tenantName}")
        appendLine("Method: ${tx.paymentMethod}${if (tx.checkNumber.isNotBlank()) " (#${tx.checkNumber})" else ""}")
        appendLine("Amount Paid: ${money(tx.amount)}")
        appendLine("--------------------------------")
        appendLine("Thank you for your payment.")
    }
}
