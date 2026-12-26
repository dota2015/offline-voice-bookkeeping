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
}
