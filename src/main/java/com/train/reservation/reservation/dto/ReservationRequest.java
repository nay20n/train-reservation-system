package com.train.reservation.reservation.dto;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

/**
 * 예약하기 요청 (프론트 → 서버)
 * {
 *   "memberId": 1, "trainRunId": 101, "departureStationId": 1, "arrivalStationId": 4,
 *   "passengers": [ { "passengerName": "홍길동", "birthDate": "1995-03-10", "seatId": 301 } ]
 * }
 * 금액은 서버가 계산하므로 받지 않는다.
 * 검증에 실패하면 400 INVALID_INPUT (GlobalExceptionHandler가 처리)
 */
public record ReservationRequest(

		@NotNull
		Integer memberId,

		@NotNull
		Integer trainRunId,

		@NotNull
		Integer departureStationId,

		@NotNull
		Integer arrivalStationId,

		@NotEmpty   // 승객이 없으면 400
		@Valid      // 승객 한 명 한 명도 검증
		List<PassengerRequest> passengers
) {
}
