package com.yimi.ledger.ui.stats

import com.google.common.truth.Truth.assertThat
import com.yimi.ledger.data.db.TransactionEntity
import org.junit.Test
import java.time.YearMonth

class StatsAnalyticsTest {
    private fun txn(
        id: Long,
        amount: Double,
        date: String,
        category: String = "餐饮",
        detailCategory: String? = "三餐外卖",
        subcategory: String? = "自己",
        type: String = "expense",
        pendingPost: Boolean = false,
        note: String = "",
        createdAt: Long = id * 1000L,
    ) = TransactionEntity(
        id = id,
        amount = amount,
        type = type,
        category = category,
        date = date,
        note = note,
        rawText = null,
        createdAt = createdAt,
        subcategory = subcategory,
        detailCategory = detailCategory,
        pendingPost = pendingPost,
    )

    @Test
    fun groupCurrentTransactionsGroupsByDimensionAndFiltersPendingAndTransfers() {
        val month = YearMonth.of(2026, 12)
        val rows = listOf(
            txn(1, 35.0, "2026-12-02", category = "餐饮", detailCategory = "三餐外卖", subcategory = "自己"),
            txn(2, 50.0, "2026-12-10", category = "餐饮", detailCategory = null, subcategory = ""),
            txn(3, 120.0, "2026-12-05", category = "母婴亲子", detailCategory = "童装玩具", subcategory = "儿子"),
            txn(4, 999.0, "2026-12-08", category = "餐饮", type = "transfer"),
            txn(5, 888.0, "2026-12-09", category = "餐饮", pendingPost = true),
            txn(6, 5000.0, "2026-12-01", category = "工资", type = "income"),
            txn(7, 40.0, "2026-11-28", category = "餐饮"),
        )

        val byCat = StatsAnalytics.groupCurrentTransactions(rows, month, StatsRange.MONTH, StatsMode.EXPENSE, StatsDimension.CATEGORY)
        assertThat(byCat.keys).containsExactly("餐饮", "母婴亲子")
        assertThat(byCat["餐饮"]!!.map { it.id }).containsExactly(2L, 1L).inOrder()
        assertThat(byCat["母婴亲子"]!!.map { it.id }).containsExactly(3L)

        val byDetail = StatsAnalytics.groupCurrentTransactions(rows, month, StatsRange.MONTH, StatsMode.EXPENSE, StatsDimension.DETAIL_CATEGORY)
        assertThat(byDetail.keys).containsExactly("三餐外卖", "待归类", "童装玩具")

        val byObject = StatsAnalytics.groupCurrentTransactions(rows, month, StatsRange.MONTH, StatsMode.EXPENSE, StatsDimension.USAGE_OBJECT)
        assertThat(byObject.keys).containsExactly("自己", "儿子")
        assertThat(byObject["自己"]!!.map { it.id }).containsExactly(2L, 1L).inOrder()
    }

    @Test
    fun buildComparisonMonthlyComputesDeltaPercentNewAndDropToZero() {
        val month = YearMonth.of(2026, 12)
        val rows = listOf(
            // Current month (2026-12)
            txn(1, 300.0, "2026-12-05", category = "餐饮", subcategory = "自己"),
            txn(2, 150.0, "2026-12-10", category = "交通", subcategory = "儿子"),
            // Previous month (2026-11)
            txn(3, 200.0, "2026-11-05", category = "餐饮", subcategory = "自己"),
            txn(4, 400.0, "2026-11-12", category = "购物", subcategory = "女儿"),
        )

        val catComp = StatsAnalytics.buildComparison(rows, month, StatsRange.MONTH, StatsMode.EXPENSE, StatsDimension.CATEGORY)
        assertThat(catComp.map { it.label }).containsExactly("餐饮", "交通", "购物").inOrder()

        val food = catComp[0]
        assertThat(food.currentTotal).isWithin(0.001).of(300.0)
        assertThat(food.previousTotal).isWithin(0.001).of(200.0)
        assertThat(food.delta).isWithin(0.001).of(100.0)
        assertThat(food.deltaPercent).isWithin(0.001).of(50.0)
        assertThat(food.isNew).isFalse()

        val traffic = catComp[1]
        assertThat(traffic.currentTotal).isWithin(0.001).of(150.0)
        assertThat(traffic.previousTotal).isWithin(0.001).of(0.0)
        assertThat(traffic.deltaPercent).isNull()
        assertThat(traffic.isNew).isTrue()

        val shopping = catComp[2]
        assertThat(shopping.currentTotal).isWithin(0.001).of(0.0)
        assertThat(shopping.previousTotal).isWithin(0.001).of(400.0)
        assertThat(shopping.delta).isWithin(0.001).of(-400.0)
        assertThat(shopping.deltaPercent).isWithin(0.001).of(-100.0)

        val prevTotal = StatsAnalytics.previousPeriodTotal(rows, month, StatsRange.MONTH, StatsMode.EXPENSE)
        assertThat(prevTotal).isWithin(0.001).of(600.0)

        val objComp = StatsAnalytics.buildComparison(rows, month, StatsRange.MONTH, StatsMode.EXPENSE, StatsDimension.USAGE_OBJECT)
        assertThat(objComp.map { it.label }).containsExactly("自己", "儿子", "女儿").inOrder()
    }

    @Test
    fun buildComparisonYearlyAndPeriodLabelsAcrossYears() {
        val jan = YearMonth.of(2026, 1)
        assertThat(StatsAnalytics.periodLabels(jan, StatsRange.MONTH)).isEqualTo("1月" to "去年12月")
        assertThat(StatsAnalytics.periodLabels(jan, StatsRange.YEAR)).isEqualTo("2026年" to "2025年")

        val rows = listOf(
            txn(1, 1200.0, "2026-03-01", category = "餐饮", subcategory = "儿子"),
            txn(2, 800.0, "2026-08-15", category = "餐饮", subcategory = "儿子"),
            txn(3, 1000.0, "2025-06-10", category = "餐饮", subcategory = "儿子"),
            txn(4, 500.0, "2024-09-20", category = "餐饮", subcategory = "儿子"),
        )
        val yearly = StatsAnalytics.buildComparison(rows, jan, StatsRange.YEAR, StatsMode.EXPENSE, StatsDimension.USAGE_OBJECT)
        assertThat(yearly).hasSize(1)
        val son = yearly.first()
        assertThat(son.currentTotal).isWithin(0.001).of(2000.0)
        assertThat(son.previousTotal).isWithin(0.001).of(1000.0)
        assertThat(son.deltaPercent).isWithin(0.001).of(100.0)
    }

    @Test
    fun buildItemHistoriesCoversSixMonthsAcrossYearBoundaryAndThreeYears() {
        val feb = YearMonth.of(2026, 2)
        val (mStart, mEnd) = StatsAnalytics.dateWindow(feb, StatsRange.MONTH)
        assertThat(mStart).isEqualTo("2025-09-01")
        assertThat(mEnd).isEqualTo("2026-02-28")

        val rows = listOf(
            txn(1, 100.0, "2025-09-10", category = "餐饮"),
            txn(2, 250.0, "2025-12-20", category = "餐饮"),
            txn(3, 300.0, "2026-02-14", category = "餐饮"),
            txn(4, 99.0, "2024-05-01", category = "餐饮"),
        )

        val monthlyHist = StatsAnalytics.buildItemHistories(rows, feb, StatsRange.MONTH, StatsMode.EXPENSE, StatsDimension.CATEGORY)["餐饮"]!!
        assertThat(monthlyHist.map { it.key }).containsExactly(
            "2025-09", "2025-10", "2025-11", "2025-12", "2026-01", "2026-02",
        ).inOrder()
        assertThat(monthlyHist.map { it.label }).containsExactly(
            "9月", "10月", "11月", "12月", "1月", "2月",
        ).inOrder()
        assertThat(monthlyHist.map { it.total }).containsExactly(100.0, 0.0, 0.0, 250.0, 0.0, 300.0).inOrder()

        val (yStart, yEnd) = StatsAnalytics.dateWindow(feb, StatsRange.YEAR)
        assertThat(yStart).isEqualTo("2024-01-01")
        assertThat(yEnd).isEqualTo("2026-12-31")

        val yearlyHist = StatsAnalytics.buildItemHistories(rows, feb, StatsRange.YEAR, StatsMode.EXPENSE, StatsDimension.CATEGORY)["餐饮"]!!
        assertThat(yearlyHist.map { it.key }).containsExactly("2024", "2025", "2026").inOrder()
        assertThat(yearlyHist.map { it.total }).containsExactly(99.0, 350.0, 300.0).inOrder()
    }
}
