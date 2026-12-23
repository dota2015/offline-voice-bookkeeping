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
}
