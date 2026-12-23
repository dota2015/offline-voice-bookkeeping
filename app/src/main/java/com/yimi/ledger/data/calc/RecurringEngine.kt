package com.yimi.ledger.data.calc

import com.yimi.ledger.data.db.RecurringFrequency
import com.yimi.ledger.data.db.RecurringKind
import com.yimi.ledger.data.db.RecurringRuleEntity
import com.yimi.ledger.data.db.TransactionEntity
import java.time.LocalDate

data class RecurringPost(
    val rule: RecurringRuleEntity,
    val transaction: TransactionEntity,
    val updatedRule: RecurringRuleEntity,
)

object RecurringEngine {
    fun duePosts(
        rules: List<RecurringRuleEntity>,
        today: LocalDate = LocalDate.now(),
        alreadyPosted: (ruleId: Long, date: String) -> Boolean = { _, _ -> false },
    ): List<RecurringPost> {
        val posts = mutableListOf<RecurringPost>()
        rules.filter { it.enabled }.forEach { rule ->
            var current = rule
            var guard = 0
            while (guard++ < 36) {
                val due = runCatching { LocalDate.parse(current.nextDate) }.getOrNull() ?: break
                if (due.isAfter(today)) break
                val key = "${current.id}:$due"
                if (current.lastPostedKey == key || alreadyPosted(current.id, due.toString())) {
                    current = current.copy(nextDate = nextDate(current, due).toString())
                    continue
                }
                if (current.kind == RecurringKind.INSTALLMENT) {
                    val total = current.totalPeriods ?: 0
                    if (current.postedPeriods >= total) break
                }
                val amount = if (current.kind == RecurringKind.INSTALLMENT) {
                    current.installmentAmount ?: current.amount
                } else {
                    current.amount
                }
                val txn = TransactionEntity(
                    amount = amount,
                    type = current.type,
                    category = current.category,
                    date = due.toString(),
                    note = current.note.ifBlank { if (current.kind == RecurringKind.INSTALLMENT) "分期" else "周期记账" },
                    rawText = current.note,
                    ledgerId = current.ledgerId,
                    accountId = current.accountId,
                    recurringRuleId = current.id,
                    pendingPost = !current.autoPost,
                )
                val postedPeriods = if (current.kind == RecurringKind.INSTALLMENT) current.postedPeriods + 1 else current.postedPeriods
                val finished = current.kind == RecurringKind.INSTALLMENT && postedPeriods >= (current.totalPeriods ?: 0)
                current = current.copy(
                    postedPeriods = postedPeriods,
                    lastPostedKey = key,
                    nextDate = nextDate(current, due).toString(),
                    enabled = !finished,
                )
                posts += RecurringPost(rule, txn, current)
            }
        }
        return posts
    }

    fun nextDate(rule: RecurringRuleEntity, from: LocalDate): LocalDate = when (rule.frequency) {
        RecurringFrequency.DAILY -> from.plusDays(1)
        RecurringFrequency.WEEKLY -> from.plusWeeks(1)
        else -> {
            val day = (rule.dayOfMonth ?: from.dayOfMonth).coerceIn(1, 28)
            val nextMonth = from.plusMonths(1)
            nextMonth.withDayOfMonth(day.coerceAtMost(nextMonth.lengthOfMonth()))
        }
    }
}
