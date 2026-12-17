package com.train.reservation.reservation.dto;

import jakarta.validation.constraints.NotNull;

/**
 * 예약 취소 요청 (프론트 → 서버)
 * { "memberId": 1 }
 * 예약한 회원만 취소할 수 있다. 검증에 실패하면 400 INVALID_INPUT
 */
public record CancelRequest(

		@NotNull
		Integer memberId
) {
}
