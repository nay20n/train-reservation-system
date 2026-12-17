package com.train.reservation.reservation.dto;

import java.math.BigDecimal;
import java.math.RoundingMode;

import com.train.reservation.reservation.Reservation;

/**
 * 예약하기 응답 (서버 → 프론트)
 * { "reservationId": 5001, "reservationCode": "R20261201-0001", "reservationStatus": "예약대기", "totalAmount": 119600 }
 */
public record ReservationResponse(
		Integer reservationId,
		String reservationCode,
		String reservationStatus,
		BigDecimal totalAmount) {

	/** 금액 119600.00 → 119600 (원화라 소수점이 없음) */
	public static ReservationResponse of(Reservation reservation, BigDecimal totalAmount) {
		return new ReservationResponse(
				reservation.getReservationId(),
				reservation.getReservationCode(),
				reservation.getReservationStatus(),
				totalAmount.setScale(0, RoundingMode.HALF_UP));
	}
}
