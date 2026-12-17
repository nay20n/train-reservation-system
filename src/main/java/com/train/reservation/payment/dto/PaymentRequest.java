package com.train.reservation.payment.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

/**
 * 결제하기 요청 (프론트 → 서버)
 * { "memberId": 1, "paymentMethod": "카드" }
 * 금액은 서버가 계산하므로 받지 않는다.
 * 검증에 실패하면 400 INVALID_INPUT (GlobalExceptionHandler가 처리)
 */
public record PaymentRequest(

		@NotNull   // 예약한 회원만 결제할 수 있다
		Integer memberId,

		@NotNull
		@Pattern(regexp = "카드|계좌이체")   // 명세의 결제수단만 허용
		String paymentMethod
) {
}
