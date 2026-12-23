package com.yimi.ledger.notify

import com.yimi.ledger.data.model.Categories
import com.yimi.ledger.data.model.ParsedTransaction
import com.yimi.ledger.nlp.DateReferenceBuilder
import java.time.LocalDate

data class PaymentNotification(
    val packageName: String,
    val title: String,
    val text: String,
)

data class ParsedPayment(
    val amount: Double,
    val merchant: String,
    val type: String,
    val category: String,
    val source: String,
)

object PaymentNotificationParser {
    const val WECHAT = "com.tencent.mm"
    const val ALIPAY = "com.eg.android.AlipayGphone"

    private val AMOUNT_PATTERNS = listOf(
        Regex("""(?:¥|￥|人民币)\s*(\d+(?:\.\d{1,2})?)"""),
        Regex("""(\d+(?:\.\d{1,2})?)\s*元"""),
        Regex("""(?:支付|付款|收款|到账|消费)\s*(\d+(?:\.\d{1,2})?)"""),
    )

    fun supports(packageName: String): Boolean =
        packageName == WECHAT || packageName == ALIPAY

    fun parse(notification: PaymentNotification, today: LocalDate = LocalDate.now()): ParsedPayment? {
        if (!supports(notification.packageName)) return null
        val blob = "${notification.title} ${notification.text}".trim()
        if (blob.isBlank()) return null
        if (!looksLikePayment(blob)) return null
        val amount = extractAmount(blob) ?: return null
        if (amount <= 0.0) return null
        val income = isIncome(stripBrandNames(blob))
        val merchant = extractMerchant(blob, notification)
        val type = if (income) Categories.TYPE_INCOME else Categories.TYPE_EXPENSE
        val category = guessCategory(merchant + blob, type)
        val source = if (notification.packageName == WECHAT) "微信" else "支付宝"
        return ParsedPayment(
            amount = amount,
            merchant = merchant.ifBlank { source },
            type = type,
            category = category,
            source = source,
        )
    }

    fun toTransaction(parsed: ParsedPayment, today: LocalDate = LocalDate.now()): ParsedTransaction {
        return ParsedTransaction(
            amount = parsed.amount,
            type = parsed.type,
            category = parsed.category,
            date = today.format(DateReferenceBuilder.ISO),
            note = parsed.merchant,
        ).sanitized()
    }

    private fun looksLikePayment(blob: String): Boolean {
        val keys = listOf("支付", "付款", "收款", "到账", "已支付", "成功付款", "微信支付", "消费", "二维码")
        return keys.any { blob.contains(it) }
    }

    private fun stripBrandNames(blob: String): String =
        blob.replace("微信支付", "微信").replace("支付宝", "")

    private fun isIncome(blob: String): Boolean {
        val incomeKeys = listOf("收款", "到账", "收到", "入账")
        val expenseKeys = listOf("付款", "支付", "消费", "已支付")
        if (incomeKeys.any { blob.contains(it) } && expenseKeys.none { blob.contains(it) }) return true
        return false
    }

    private fun extractAmount(blob: String): Double? {
        for (pattern in AMOUNT_PATTERNS) {
            val match = pattern.find(blob) ?: continue
            return match.groupValues[1].toDoubleOrNull()
        }
        return null
    }

    private fun extractMerchant(blob: String, notification: PaymentNotification): String {
        val patterns = listOf(
            Regex("""向(.+?)(?:付款|支付)"""),
            Regex("""(?:付款给|支付给)(.+?)(?:\d|¥|￥|元|$)"""),
            Regex("""商户[:：]\s*(.+)"""),
            Regex("""(.+?)收款"""),
        )
        for (pattern in patterns) {
            val match = pattern.find(blob) ?: continue
            val name = match.groupValues[1].trim().trim('，', ',', '。', ' ')
            if (name.length in 1..20 && !name.contains("成功")) return name
        }
        val title = notification.title.trim()
        if (title.isNotBlank() && title !in listOf("微信支付", "支付宝", "支付宝通知")) {
            return title.take(20)
        }
        return ""
    }

    private fun guessCategory(text: String, type: String): String {
        if (type == Categories.TYPE_INCOME) return "其他"
        val table = listOf(
            "美团" to "餐饮", "饿了么" to "餐饮", "瑞幸" to "餐饮", "星巴克" to "餐饮", "餐" to "餐饮",
            "滴滴" to "交通", "地铁" to "交通", "出行" to "交通",
            "淘宝" to "购物", "京东" to "购物", "超市" to "购物",
            "医院" to "医疗", "药" to "医疗",
            "话费" to "通讯", "移动" to "通讯", "联通" to "通讯", "电信" to "通讯",
        )
        for ((k, v) in table) if (text.contains(k)) return v
        return "其他"
    }
}
