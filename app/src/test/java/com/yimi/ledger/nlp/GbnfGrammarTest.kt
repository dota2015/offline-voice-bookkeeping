package com.yimi.ledger.nlp

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GbnfGrammarTest {
    @Test
    fun keepsEachRuleOnOneLineForLlamaCpp() {
        val rules = GbnfGrammar.BOOKKEEPING.lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .toList()
        assertTrue(rules.any { it.startsWith("root ::=") })
        assertTrue(rules.any { it.startsWith("object ::=") && it.contains("amount") && it.contains("note") })
        rules.forEach { line ->
            assertTrue("rule must contain ::= : $line", line.contains("::="))
        }
        assertFalse(GbnfGrammar.BOOKKEEPING.contains("<think>"))
    }

    @Test
    fun dynamicGrammarKeepsCustomPrimaryCategoriesOnOneLine() {
        val grammar = GbnfGrammar.dynamic(listOf("餐饮", "购物", "学习教育", "自定义分类", "转账"))
        val categoryRule = grammar.lineSequence().map { it.trim() }.first { it.startsWith("category ::=") }
        assertTrue(categoryRule.contains("\\\"学习教育\\\""))
        assertTrue(categoryRule.contains("\\\"自定义分类\\\""))
        assertTrue(categoryRule.contains("\\\"购物\\\""))
        assertFalse(categoryRule.contains("\\\"工资\\\""))
        grammar.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.forEach { line ->
            assertTrue("rule must contain ::= : $line", line.contains("::="))
        }
    }

    @Test
    fun coupledGrammarBindsTypeCategoryAndDetailCategory() {
        val grammar = GbnfGrammar.dynamic(
            expenseCategories = listOf("餐饮", "母婴亲子"),
            incomeCategories = listOf("工资"),
            subcategories = mapOf(
                "餐饮" to listOf("三餐外卖", "聚餐请客"),
                "母婴亲子" to listOf("童装玩具"),
                "工资" to listOf("工资", "奖金"),
                "转账" to listOf("账户互转"),
            ),
        )
        val lines = grammar.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList()
        lines.forEach { line ->
            assertTrue("rule must contain ::= : $line", line.contains("::="))
        }
        val objectRule = lines.first { it.startsWith("object ::=") }
        assertTrue(objectRule.indexOf("note") < objectRule.indexOf("classification"))
        assertTrue(objectRule.contains("usageObject"))
        val expenseRule = lines.first { it.startsWith("expense-pair ::=") }
        assertTrue(expenseRule.contains("\\\"餐饮\\\""))
        assertTrue(expenseRule.contains("\\\"聚餐请客\\\""))
        assertTrue(expenseRule.contains("\\\"童装玩具\\\""))
        assertFalse(expenseRule.contains("\\\"工资\\\""))
        val incomeRule = lines.first { it.startsWith("income-pair ::=") }
        assertTrue(incomeRule.contains("\\\"工资\\\""))
        assertTrue(incomeRule.contains("\\\"奖金\\\""))
        assertFalse(incomeRule.contains("\\\"童装玩具\\\""))
        val usageRule = lines.first { it.startsWith("usage-object ::=") }
        assertTrue(usageRule.contains("\\\"自己\\\""))
        assertTrue(usageRule.contains("\\\"女儿\\\""))
        assertFalse(lines.any { it.startsWith("ws ::=") })
        val baseLines = GbnfGrammar.BOOKKEEPING.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList()
        for (prefix in listOf("number ::=", "date ::=", "string ::=")) {
            assertTrue(
                "mismatch for $prefix",
                lines.first { it.startsWith(prefix) } == baseLines.first { it.startsWith(prefix) },
            )
        }
    }
}
