package com.train.reservation.reservation.dto;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalTime;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.train.reservation.reservation.ReservationSummaryRow;

/**
 * 내 예약 목록 응답 한 건 (서버 → 프론트)
 * { "reservationId": 5001, "reservationCode": "R20261201-0001", "reservationStatus": "예약확정",
 *   "trainNo": "KTX 001", "runDate": "2026-12-01",
 *   "departureStationName": "서울", "departureTime": "06:00",
 *   "arrivalStationName": "부산", "arrivalTime": "08:40",
 *   "passengerCount": 2, "totalAmount": 119600 }
 */
public record ReservationSummaryResponse(
		Integer reservationId,
		String reservationCode,
		String reservationStatus,
		String trainNo,
		LocalDate runDate,
		String departureStationName,
		@JsonFormat(pattern = "HH:mm") LocalTime departureTime,
		String arrivalStationName,
		@JsonFormat(pattern = "HH:mm") LocalTime arrivalTime,
		Integer passengerCount,
		BigDecimal totalAmount) {

	/** 금액 119600.00 → 119600 (원화라 소수점이 없음) */
	public static ReservationSummaryResponse from(ReservationSummaryRow row) {
		return new ReservationSummaryResponse(
				row.reservationId(),
				row.reservationCode(),
				row.reservationStatus(),
				row.trainNo(),
				row.runDate(),
				row.departureStationName(),
				row.departureTime(),
				row.arrivalStationName(),
				row.arrivalTime(),
				row.passengerCount(),
				row.totalAmount().setScale(0, RoundingMode.HALF_UP));
	}
}
