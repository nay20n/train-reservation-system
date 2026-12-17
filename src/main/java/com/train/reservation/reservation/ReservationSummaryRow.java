package com.train.reservation.reservation;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;

/**
 * 내 예약 목록 쿼리 결과 한 행 (ReservationRepository.findSummariesByMemberId)
 * 예약 1건 = 1행. 승객 수와 총액은 예약상세를 묶어서 센다.
 */
public record ReservationSummaryRow(
		Integer reservationId,
		String reservationCode,
		String reservationStatus,
		String trainNo,
		LocalDate runDate,
		String departureStationName,
		LocalTime departureTime,
		String arrivalStationName,
		LocalTime arrivalTime,
		Integer passengerCount,
		BigDecimal totalAmount) {
}
