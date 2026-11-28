package com.train.reservation.member.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * 로그인 요청 (프론트 → 서버)
 * { "loginId": "train01", "password": "1234" }
 *
 * 비어 있으면 400 INVALID_INPUT (GlobalExceptionHandler가 처리)
 */
public record LoginRequest(

		@NotBlank
		String loginId,

		@NotBlank
		String password
) {
}
