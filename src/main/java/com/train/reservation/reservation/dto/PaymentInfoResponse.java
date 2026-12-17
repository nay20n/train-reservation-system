package com.train.reservation.reservation.dto;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.train.reservation.payment.Payment;
import com.train.reservation.payment.Refund;

/**
 * 예약 상세 응답의 결제 정보
 * { "paymentMethod": "카드", "paymentAmount": 119600, "paymentStatus": "환불",
 *   "refundAmount": 119600, "refundedAt": "2026-12-17 16:30" }
 * 환불 전이면 refundAmount, refundedAt 은 null
 */
public record PaymentInfoResponse(
		String paymentMethod,
		BigDecimal paymentAmount,
		String paymentStatus,
		BigDecimal refundAmount,
		@JsonFormat(pattern = "yyyy-MM-dd HH:mm") LocalDateTime refundedAt) {

	/** 금액 119600.00 → 119600 (원화라 소수점이 없음). refund 가 없으면(null) 환불 정보는 null */
	public static PaymentInfoResponse of(Payment payment, Refund refund) {
		return new PaymentInfoResponse(
				payment.getPaymentMethod(),
				payment.getPaymentAmount().setScale(0, RoundingMode.HALF_UP),
				payment.getPaymentStatus(),
				refund == null ? null : refund.getRefundAmount().setScale(0, RoundingMode.DOWN),
				refund == null ? null : refund.getRefundedAt());
	}
}
