package com.train.reservation.reservation.dto;

import java.time.LocalDate;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * 예약하기 요청의 승객 한 명 (승객 1명당 좌석 1개)
 * { "passengerName": "홍길동", "birthDate": "1995-03-10", "seatId": 301 }
 */
public record PassengerRequest(

		@NotBlank
		@Size(max = 50)   // passenger.passenger_name VARCHAR(50)
		String passengerName,

		LocalDate birthDate,   // passenger.birth_date 는 NULL 허용이라 선택값

		@NotNull
		Integer seatId
) {
}
