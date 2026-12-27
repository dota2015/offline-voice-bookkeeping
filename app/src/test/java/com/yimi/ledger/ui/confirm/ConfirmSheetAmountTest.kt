package com.yimi.ledger.ui.confirm

import org.junit.Assert.assertEquals
import org.junit.Test

class ConfirmSheetAmountTest {
    @Test
    fun keepsIntermediateDecimalStatesWhileTyping() {
        assertEquals("12.", sanitizeDecimalInput("12."))
        assertEquals("12.0", sanitizeDecimalInput("12.0"))
        assertEquals("12.05", sanitizeDecimalInput("12.05"))
        assertEquals("12.05", sanitizeDecimalInput("12.059"))
        assertEquals("0.5", sanitizeDecimalInput(".5"))
        assertEquals("12.5", sanitizeDecimalInput("12..5a"))
    }
}
