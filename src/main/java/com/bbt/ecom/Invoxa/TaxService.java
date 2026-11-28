package com.bbt.ecom.Invoxa;

import java.math.BigDecimal;

import org.springframework.stereotype.Component;

/** Resolves the effective GST rate from product/order data and configuration. */
@Component
class TaxService {
	private final AppProperties properties;

	TaxService(AppProperties properties) {
		this.properties = properties;
	}

	boolean enabled() {
		return properties.gstEnabled();
	}

	BigDecimal rateFor(Product product) {
		if (!enabled()) {
			return BigDecimal.ZERO.setScale(2);
		}
		return TaxMath.normalize(product.getGstPercent() != null
				? product.getGstPercent()
				: properties.gstPercent());
	}

	BigDecimal rateFor(OrderLine line) {
		if (!enabled()) {
			return BigDecimal.ZERO.setScale(2);
		}
		return TaxMath.normalize(line.getGstPercent());
	}

	BigDecimal taxFor(BigDecimal taxable, BigDecimal rate) {
		return TaxMath.amount(taxable, rate);
	}
}
