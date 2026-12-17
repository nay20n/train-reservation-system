package com.train.reservation.payment.dto;

import java.math.BigDecimal;
import java.math.RoundingMode;

import com.train.reservation.payment.Payment;
import com.train.reservation.reservation.Reservation;

/**
 * 결제하기 응답 (서버 → 프론트)
 * { "paymentId": 3001, "paymentAmount": 119600, "paymentStatus": "결제완료", "reservationStatus": "예약확정" }
 */
public record PaymentResponse(
		Integer paymentId,
		BigDecimal paymentAmount,
		String paymentStatus,
		String reservationStatus) {

	/** 금액 119600.00 → 119600 (원화라 소수점이 없음) */
	public static PaymentResponse of(Payment payment, Reservation reservation) {
		return new PaymentResponse(
				payment.getPaymentId(),
				payment.getPaymentAmount().setScale(0, RoundingMode.HALF_UP),
				payment.getPaymentStatus(),
				reservation.getReservationStatus());
	}
}
