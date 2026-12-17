package com.train.reservation.reservation.dto;

import java.math.BigDecimal;
import java.math.RoundingMode;

import com.train.reservation.reservation.ReservationPassengerRow;

/**
 * 예약 상세 응답의 승객 한 명
 * { "passengerName": "홍길동", "carNo": 3, "seatNo": "1A", "seatClass": "일반실", "fareAmount": 59800, "ticketStatus": "발권" }
 * 결제 전이면 ticketStatus 는 null
 */
public record PassengerDetailResponse(
		String passengerName,
		Integer carNo,
		String seatNo,
		String seatClass,
		BigDecimal fareAmount,
		String ticketStatus) {

	/** 금액 59800.00 → 59800 (원화라 소수점이 없음) */
	public static PassengerDetailResponse from(ReservationPassengerRow row) {
		return new PassengerDetailResponse(
				row.passengerName(),
				row.carNo(),
				row.seatNo(),
				row.seatClass(),
				row.fareAmount().setScale(0, RoundingMode.HALF_UP),
				row.ticketStatus());
	}
}
