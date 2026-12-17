package com.train.reservation.payment;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.train.reservation.payment.dto.PaymentRequest;
import com.train.reservation.payment.dto.PaymentResponse;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

/**
 * 결제 API (API명세 7. 결제하기)
 */
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class PaymentController {

	private final PaymentService paymentService;

	/**
	 * 7. 결제하기  POST /api/reservations/{reservationId}/payment
	 * 요청 { "memberId": 1, "paymentMethod": "카드" }
	 * 성공 201 { "paymentId": 3001, "paymentAmount": 119600, "paymentStatus": "결제완료", "reservationStatus": "예약확정" }
	 * 400 INVALID_INPUT / 404 RESERVATION_NOT_FOUND / 409 ALREADY_PAID, RESERVATION_CANCELLED
	 */
	@PostMapping("/reservations/{reservationId}/payment")
	public ResponseEntity<PaymentResponse> pay(@PathVariable("reservationId") Integer reservationId,
			@Valid @RequestBody PaymentRequest request) {
		PaymentResponse response = paymentService.pay(reservationId, request);
		return ResponseEntity.status(HttpStatus.CREATED).body(response);
	}
}
