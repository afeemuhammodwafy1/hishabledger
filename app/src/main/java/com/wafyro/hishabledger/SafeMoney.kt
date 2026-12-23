package com.wafyro.hishabledger

/**
 * Overflow-safe integer-only arithmetic for monetary values (Taka stored as Long).
 * Never uses floating-point math and never silently wraps or clamps incorrect values.
 */
object SafeMoney {

    fun add(a: Long, b: Long): Long = Math.addExact(a, b)

    fun subtract(a: Long, b: Long): Long = Math.subtractExact(a, b)

    fun negate(a: Long): Long = Math.negateExact(a)

    /** Applies a single transaction to a running balance, throwing ArithmeticException on overflow. */
    fun applyTx(currentBalance: Long, tx: Tx): Long {
        require(tx.amount > 0L) { "Transaction amount must be positive." }
        return if (tx.type == TxType.PAYMENT) {
            subtract(currentBalance, tx.amount)
        } else {
            add(currentBalance, tx.amount)
        }
    }

    /** Safely sums a sequence of non-negative or signed Long values, throwing on overflow. */
    fun sum(values: Iterable<Long>): Long {
        var total = 0L
        for (v in values) {
            total = add(total, v)
        }
        return total
    }

    /** Safely sums amounts without throwing, returning null when an overflow occurs. */
    fun addOrNull(a: Long, b: Long): Long? = try {
        add(a, b)
    } catch (_: ArithmeticException) {
        null
    }

    fun subtractOrNull(a: Long, b: Long): Long? = try {
        subtract(a, b)
    } catch (_: ArithmeticException) {
        null
    }

    /**
     * Parses a user-entered integer amount string safely.
     * Rejects blank, negative, decimal, non-digit, zero, or overflowing input.
     */
    fun parsePositiveAmount(raw: String): Long? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty() || !trimmed.all { it in '0'..'9' }) return null
        val value = trimmed.toLongOrNull() ?: return null
        return value.takeIf { it > 0L }
    }

    /**
     * Parses an optional opening balance string safely.
     * Blank returns 0L; invalid, negative, decimal, or overflowing strings return null.
     */
    fun parseOptionalNonNegativeAmount(raw: String): Long? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return 0L
        if (!trimmed.all { it in '0'..'9' }) return null
        val value = trimmed.toLongOrNull() ?: return null
        return value.takeIf { it >= 0L }
    }
}
