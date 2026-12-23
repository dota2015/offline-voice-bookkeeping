package com.yimi.ledger.data.model

object Categories {
    const val TYPE_EXPENSE = "expense"
    const val TYPE_INCOME = "income"

    val EXPENSE = listOf("餐饮", "交通", "购物", "娱乐", "居住", "医疗", "通讯", "其他")
    val INCOME = listOf("工资", "兼职", "红包", "理财", "其他")

    fun of(type: String): List<String> =
        if (type == TYPE_INCOME) INCOME else EXPENSE

    fun normalize(type: String, category: String): String {
        val allowed = of(type)
        return if (category in allowed) category else "其他"
    }

    fun isIncome(type: String): Boolean = type == TYPE_INCOME
}
