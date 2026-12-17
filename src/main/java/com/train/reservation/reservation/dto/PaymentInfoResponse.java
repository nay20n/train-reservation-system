package com.train.reservation.reservation.dto;

import java.math.BigDecimal;
import java.math.RoundingMode;

import com.train.reservation.payment.Payment;

/**
 * 예약 상세 응답의 결제 정보
 * { "paymentMethod": "카드", "paymentAmount": 119600, "paymentStatus": "결제완료" }
 */
public record PaymentInfoResponse(
		String paymentMethod,
		BigDecimal paymentAmount,
		String paymentStatus) {

	/** 금액 119600.00 → 119600 (원화라 소수점이 없음) */
	public static PaymentInfoResponse from(Payment payment) {
		return new PaymentInfoResponse(
				payment.getPaymentMethod(),
				payment.getPaymentAmount().setScale(0, RoundingMode.HALF_UP),
				payment.getPaymentStatus());
	}
}
