package com.train.reservation.reservation.dto;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * 예약 취소 응답 (서버 → 프론트)
 * { "reservationStatus": "예약취소", "refundAmount": 119600 }
 * 결제 전에 취소했거나 출발 2일 전 미만이면 refundAmount 는 0
 */
public record CancelResponse(
		String reservationStatus,
		BigDecimal refundAmount) {

	public static CancelResponse of(String reservationStatus, BigDecimal refundAmount) {
		return new CancelResponse(reservationStatus, refundAmount.setScale(0, RoundingMode.DOWN));
	}
}
