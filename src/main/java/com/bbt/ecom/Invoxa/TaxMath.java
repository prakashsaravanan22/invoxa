package com.bbt.ecom.Invoxa;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Pure GST arithmetic shared by cart, order snapshots and invoices. */
final class TaxMath {
	private TaxMath() {
	}

	static BigDecimal normalize(BigDecimal rate) {
		return rate == null ? BigDecimal.ZERO.setScale(2) : rate;
	}

	static BigDecimal amount(BigDecimal taxable, BigDecimal rate) {
		BigDecimal normalized = normalize(rate);
		if (taxable == null || taxable.signum() == 0 || normalized.signum() == 0) {
			return BigDecimal.ZERO.setScale(2);
		}
		return taxable.multiply(normalized)
				.divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
	}

	static BigDecimal blendedPercent(BigDecimal subtotal, BigDecimal taxAmount) {
		if (subtotal == null || subtotal.signum() == 0) {
			return BigDecimal.ZERO.setScale(2);
		}
		return taxAmount.multiply(BigDecimal.valueOf(100))
				.divide(subtotal, 2, RoundingMode.HALF_UP);
	}
}
