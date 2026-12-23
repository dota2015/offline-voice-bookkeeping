package com.yimi.ledger.notify

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class PaymentNotificationParserTest {
    @Test
    fun wechatPayExpense() {
        val parsed = PaymentNotificationParser.parse(
            PaymentNotification(
                packageName = PaymentNotificationParser.WECHAT,
                title = "微信支付",
                text = "已支付¥25.00 美团外卖",
            ),
        )
        assertNotNull(parsed)
        assertEquals(25.0, parsed!!.amount, 0.0001)
        assertEquals("expense", parsed.type)
        assertEquals("餐饮", parsed.category)
    }

    @Test
    fun alipaySuccessPayment() {
        val parsed = PaymentNotificationParser.parse(
            PaymentNotification(
                packageName = PaymentNotificationParser.ALIPAY,
                title = "支付宝",
                text = "你已成功付款18.50元 瑞幸咖啡",
            ),
        )
        assertNotNull(parsed)
        assertEquals(18.50, parsed!!.amount, 0.0001)
        assertEquals("expense", parsed.type)
    }

    @Test
    fun wechatIncome() {
        val parsed = PaymentNotificationParser.parse(
            PaymentNotification(
                packageName = PaymentNotificationParser.WECHAT,
                title = "微信支付",
                text = "收款到账200.00元",
            ),
        )
        assertNotNull(parsed)
        assertEquals("income", parsed!!.type)
        assertEquals(200.0, parsed.amount, 0.0001)
    }

    @Test
    fun ignoreUnrelatedPackage() {
        assertNull(
            PaymentNotificationParser.parse(
                PaymentNotification("com.example.other", "支付", "已支付¥10.00"),
            ),
        )
    }

    @Test
    fun ignoreNonPaymentChat() {
        assertNull(
            PaymentNotificationParser.parse(
                PaymentNotification(PaymentNotificationParser.WECHAT, "张三", "晚上一起吃饭吗"),
            ),
        )
    }
}
