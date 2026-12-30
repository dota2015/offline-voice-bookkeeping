package com.yimi.ledger.ui.stats

import com.yimi.ledger.data.db.TransactionEntity
import java.time.YearMonth

data class ComparisonItem(
    val label: String,
    val currentTotal: Double,
    val previousTotal: Double,
    val currentCount: Int,
    val previousCount: Int,
) {
    val delta: Double get() = currentTotal - previousTotal
    val deltaPercent: Double? get() = if (previousTotal > 0.0) (delta / previousTotal) * 100.0 else null
    val isNew: Boolean get() = previousTotal <= 0.0 && currentTotal > 0.0
}

data class HistoryBucket(
    val key: String,
    val label: String,
    val total: Double,
)

object StatsAnalytics {
    fun dateWindow(month: YearMonth, range: StatsRange): Pair<String, String> = when (range) {
        StatsRange.MONTH -> month.minusMonths(5).atDay(1).toString() to month.atEndOfMonth().toString()
        StatsRange.YEAR -> "%04d-01-01".format(month.year - 2) to "%04d-12-31".format(month.year)
    }

    fun periodPrefixes(month: YearMonth, range: StatsRange): Pair<String, String> = when (range) {
        StatsRange.MONTH -> month.toString() to month.minusMonths(1).toString()
        StatsRange.YEAR -> "%04d".format(month.year) to "%04d".format(month.year - 1)
    }

    fun periodLabels(month: YearMonth, range: StatsRange): Pair<String, String> = when (range) {
        StatsRange.MONTH -> {
            val prev = month.minusMonths(1)
            val currLabel = "${month.monthValue}月"
            val prevLabel = if (prev.year == month.year) "${prev.monthValue}月" else "去年${prev.monthValue}月"
            currLabel to prevLabel
        }
        StatsRange.YEAR -> "${month.year}年" to "${month.year - 1}年"
    }

    fun labelOf(txn: TransactionEntity, dimension: StatsDimension): String = when (dimension) {
        StatsDimension.CATEGORY -> txn.category
        StatsDimension.DETAIL_CATEGORY -> txn.detailCategory?.takeIf { it.isNotEmpty() } ?: "待归类"
        StatsDimension.USAGE_OBJECT -> txn.subcategory?.takeIf { it.isNotEmpty() } ?: "自己"
    }

    fun groupCurrentTransactions(
        transactions: List<TransactionEntity>,
        month: YearMonth,
        range: StatsRange,
        mode: StatsMode,
        dimension: StatsDimension,
    ): Map<String, List<TransactionEntity>> {
        val (currentPrefix, _) = periodPrefixes(month, range)
        return filterByMode(transactions, mode)
            .filter { it.date.startsWith(currentPrefix) }
            .groupBy { labelOf(it, dimension) }
            .mapValues { (_, list) ->
                list.sortedWith(
                    compareByDescending<TransactionEntity> { it.date }
                        .thenByDescending { it.createdAt }
                        .thenByDescending { it.id },
                )
            }
    }

    fun buildComparison(
        transactions: List<TransactionEntity>,
        month: YearMonth,
        range: StatsRange,
        mode: StatsMode,
        dimension: StatsDimension,
    ): List<ComparisonItem> {
        val (currentPrefix, previousPrefix) = periodPrefixes(month, range)
        val filtered = filterByMode(transactions, mode)
        val currentMap = filtered
            .filter { it.date.startsWith(currentPrefix) }
            .groupBy { labelOf(it, dimension) }
        val previousMap = filtered
            .filter { it.date.startsWith(previousPrefix) }
            .groupBy { labelOf(it, dimension) }
        val allLabels = (currentMap.keys + previousMap.keys)
        return allLabels.map { label ->
            val curr = currentMap[label].orEmpty()
            val prev = previousMap[label].orEmpty()
            ComparisonItem(
                label = label,
                currentTotal = curr.sumOf { it.amount },
                previousTotal = prev.sumOf { it.amount },
                currentCount = curr.size,
                previousCount = prev.size,
            )
        }.sortedWith(
            compareByDescending<ComparisonItem> { it.currentTotal }
                .thenByDescending { it.previousTotal }
                .thenBy { it.label },
        )
    }

    fun previousPeriodTotal(
        transactions: List<TransactionEntity>,
        month: YearMonth,
        range: StatsRange,
        mode: StatsMode,
    ): Double {
        val (_, previousPrefix) = periodPrefixes(month, range)
        return filterByMode(transactions, mode)
            .filter { it.date.startsWith(previousPrefix) }
            .sumOf { it.amount }
    }

    fun buildItemHistories(
        transactions: List<TransactionEntity>,
        month: YearMonth,
        range: StatsRange,
        mode: StatsMode,
        dimension: StatsDimension,
    ): Map<String, List<HistoryBucket>> {
        val bucketsSpec: List<Pair<String, String>> = when (range) {
            StatsRange.MONTH -> (5 downTo 0).map { offset ->
                val ym = month.minusMonths(offset.toLong())
                ym.toString() to "${ym.monthValue}月"
            }
            StatsRange.YEAR -> (2 downTo 0).map { offset ->
                val year = month.year - offset
                "%04d".format(year) to "${year}年"
            }
        }
        val keyLen = if (range == StatsRange.MONTH) 7 else 4
        val validKeys = bucketsSpec.map { it.first }.toSet()
        val filtered = filterByMode(transactions, mode)
            .filter { it.date.length >= keyLen && it.date.substring(0, keyLen) in validKeys }
        val byLabel = filtered.groupBy { labelOf(it, dimension) }
        return byLabel.mapValues { (_, list) ->
            val sumByKey = list.groupBy { it.date.substring(0, keyLen) }
                .mapValues { (_, items) -> items.sumOf { it.amount } }
            bucketsSpec.map { (key, label) ->
                HistoryBucket(key = key, label = label, total = sumByKey[key] ?: 0.0)
            }
        }
    }

    private fun filterByMode(
        transactions: List<TransactionEntity>,
        mode: StatsMode,
    ): List<TransactionEntity> {
        val expectedType = if (mode == StatsMode.EXPENSE) "expense" else "income"
        return transactions.filter { !it.pendingPost && it.type == expectedType }
    }
}
