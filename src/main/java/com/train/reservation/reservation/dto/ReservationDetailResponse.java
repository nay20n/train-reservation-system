package com.train.reservation.reservation.dto;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.train.reservation.reservation.ReservationSummaryRow;

/**
 * 9. 예약 상세 응답 (서버 → 프론트). reservation_detail 테이블 한 행이 아니라 예약 1건 전체다.
 * { "reservationId": 5001, "reservationCode": "R20261201-0001", "reservationStatus": "예약확정",
 *   "trainNo": "KTX 001", "runDate": "2026-12-01",
 *   "departureStationName": "서울", "departureTime": "06:00",
 *   "arrivalStationName": "부산", "arrivalTime": "08:40",
 *   "passengers": [ ... ], "payment": { ... } }
 * 결제 전이면 payment 는 null
 */
public record ReservationDetailResponse(
		Integer reservationId,
		String reservationCode,
		String reservationStatus,
		String trainNo,
		LocalDate runDate,
		String departureStationName,
		@JsonFormat(pattern = "HH:mm") LocalTime departureTime,
		String arrivalStationName,
		@JsonFormat(pattern = "HH:mm") LocalTime arrivalTime,
		List<PassengerDetailResponse> passengers,
		PaymentInfoResponse payment) {

	public static ReservationDetailResponse of(ReservationSummaryRow summary,
			List<PassengerDetailResponse> passengers, PaymentInfoResponse payment) {
		return new ReservationDetailResponse(
				summary.reservationId(),
				summary.reservationCode(),
				summary.reservationStatus(),
				summary.trainNo(),
				summary.runDate(),
				summary.departureStationName(),
				summary.departureTime(),
				summary.arrivalStationName(),
				summary.arrivalTime(),
				passengers,
				payment);
	}
}
