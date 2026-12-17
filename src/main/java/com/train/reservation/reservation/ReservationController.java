package com.train.reservation.reservation;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.train.reservation.reservation.dto.ReservationRequest;
import com.train.reservation.reservation.dto.ReservationResponse;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

/**
 * 예약 API (API명세 6. 예약하기)
 */
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class ReservationController {

	private final ReservationService reservationService;

	/**
	 * 6. 예약하기  POST /api/reservations
	 * 성공 201 { "reservationId": 5001, "reservationCode": "R20261201-0001", "reservationStatus": "예약대기", "totalAmount": 119600 }
	 * 400 INVALID_INPUT / 404 TRAIN_RUN_NOT_FOUND / 409 SEAT_ALREADY_RESERVED
	 */
	@PostMapping("/reservations")
	public ResponseEntity<ReservationResponse> reserve(@Valid @RequestBody ReservationRequest request) {
		ReservationResponse response = reservationService.reserve(request);
		return ResponseEntity.status(HttpStatus.CREATED).body(response);
	}
}
