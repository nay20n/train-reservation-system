package com.train.reservation.reservation;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.train.reservation.reservation.dto.CancelRequest;
import com.train.reservation.reservation.dto.CancelResponse;
import com.train.reservation.reservation.dto.ReservationDetailResponse;
import com.train.reservation.reservation.dto.ReservationRequest;
import com.train.reservation.reservation.dto.ReservationResponse;
import com.train.reservation.reservation.dto.ReservationSummaryResponse;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

/**
 * 예약 API (API명세 6. 예약하기, 8. 내 예약 목록, 9. 예약 상세, 10. 예약 취소)
 */
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class ReservationController {

	private final ReservationService reservationService;
	private final ReservationCancelService reservationCancelService;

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

	/**
	 * 8. 내 예약 목록  GET /api/reservations?memberId=1
	 * 성공 200 [ { "reservationId": 5001, ..., "passengerCount": 2, "totalAmount": 119600 } ], 없으면 []
	 * memberId 가 빠지거나 숫자가 아니면 400 INVALID_INPUT
	 * 파라미터 이름을 직접 적는다: STS는 -parameters 없이 컴파일해서 변수 이름을 읽을 수 없다.
	 */
	@GetMapping("/reservations")
	public ResponseEntity<List<ReservationSummaryResponse>> getMyReservations(
			@RequestParam("memberId") Integer memberId) {
		return ResponseEntity.ok(reservationService.getMyReservations(memberId));
	}

	/**
	 * 9. 예약 상세  GET /api/reservations/{reservationId}?memberId=1
	 * 성공 200 { "reservationId": 5001, ..., "passengers": [ ... ], "payment": { ... } }, 결제 전이면 payment 는 null
	 * 없는 예약이거나 다른 회원의 예약이면 404 RESERVATION_NOT_FOUND
	 * memberId 가 빠지거나 ID가 숫자가 아니면 400 INVALID_INPUT
	 */
	@GetMapping("/reservations/{reservationId}")
	public ResponseEntity<ReservationDetailResponse> getReservation(
			@PathVariable("reservationId") Integer reservationId,
			@RequestParam("memberId") Integer memberId) {
		return ResponseEntity.ok(reservationService.getReservation(reservationId, memberId));
	}

	/**
	 * 10. 예약 취소  POST /api/reservations/{reservationId}/cancel
	 * 요청 { "memberId": 1 }
	 * 성공 200 { "reservationStatus": "예약취소", "refundAmount": 119600 } (결제 전이면 0, 환불은 출발까지 남은 시간에 따라)
	 * 400 INVALID_INPUT / 404 RESERVATION_NOT_FOUND / 409 ALREADY_CANCELLED, ALREADY_DEPARTED
	 */
	@PostMapping("/reservations/{reservationId}/cancel")
	public ResponseEntity<CancelResponse> cancel(@PathVariable("reservationId") Integer reservationId,
			@Valid @RequestBody CancelRequest request) {
		return ResponseEntity.ok(reservationCancelService.cancel(reservationId, request));
	}
}
