package com.wafyro.hishabledger

import org.junit.Assert.*
import org.junit.Test

class SafeMoneyTest {

    private fun tx(amount: Long, type: TxType) = Tx(
        id = java.util.UUID.randomUUID().toString(),
        shopId = "s1",
        amount = amount,
        type = type,
        timestamp = 1000L,
        transactionDate = 1000L
    )

    @Test
    fun normalPurchasesPartialPaymentsAndAdvanceBalance() {
        var bal = 0L
        bal = SafeMoney.applyTx(bal, tx(1000L, TxType.DUE))
        bal = SafeMoney.applyTx(bal, tx(500L, TxType.DUE))
        bal = SafeMoney.applyTx(bal, tx(600L, TxType.PAYMENT))
        assertEquals(900L, bal) // 1500 - 600 = 900

        bal = SafeMoney.applyTx(bal, tx(1200L, TxType.PAYMENT))
        assertEquals(-300L, bal) // 300 advance credit
    }

    @Test
    fun largeValidValuesAndBoundaryChecks() {
        val half = Long.MAX_VALUE / 2L
        assertEquals(half * 2L, SafeMoney.add(half, half))
        assertEquals(0L, SafeMoney.subtract(Long.MAX_VALUE, Long.MAX_VALUE))
        assertEquals(Long.MAX_VALUE, SafeMoney.sum(listOf(half, half, 1L)))
    }

    @Test(expected = ArithmeticException::class)
    fun addOverflowThrowsInsteadOfWrapping() {
        SafeMoney.add(Long.MAX_VALUE, 1L)
    }

    @Test(expected = ArithmeticException::class)
    fun subtractOverflowThrowsInsteadOfWrapping() {
        SafeMoney.subtract(Long.MIN_VALUE, 1L)
    }

    @Test(expected = ArithmeticException::class)
    fun negateMinValueThrowsInsteadOfWrapping() {
        SafeMoney.negate(Long.MIN_VALUE)
    }

    @Test
    fun addOrNullAndSubtractOrNullReturnNullOnOverflow() {
        assertNull(SafeMoney.addOrNull(Long.MAX_VALUE, 1L))
        assertNull(SafeMoney.subtractOrNull(Long.MIN_VALUE, 1L))
        assertEquals(42L, SafeMoney.addOrNull(40L, 2L))
    }

    @Test(expected = IllegalArgumentException::class)
    fun applyTxRejectsZeroOrNegativeAmount() {
        SafeMoney.applyTx(0L, tx(0L, TxType.DUE))
    }

    @Test
    fun parsePositiveAndOptionalAmountsRejectInvalidInputs() {
        assertEquals(250L, SafeMoney.parsePositiveAmount("250"))
        assertNull(SafeMoney.parsePositiveAmount(""))
        assertNull(SafeMoney.parsePositiveAmount("0"))
        assertNull(SafeMoney.parsePositiveAmount("-5"))
        assertNull(SafeMoney.parsePositiveAmount("12.5"))
        assertNull(SafeMoney.parsePositiveAmount("999999999999999999999999"))

        assertEquals(0L, SafeMoney.parseOptionalNonNegativeAmount(""))
        assertEquals(0L, SafeMoney.parseOptionalNonNegativeAmount("0"))
        assertEquals(500L, SafeMoney.parseOptionalNonNegativeAmount("500"))
        assertNull(SafeMoney.parseOptionalNonNegativeAmount("-10"))
        assertNull(SafeMoney.parseOptionalNonNegativeAmount("10.2"))
        assertNull(SafeMoney.parseOptionalNonNegativeAmount("abc"))
    }
}
