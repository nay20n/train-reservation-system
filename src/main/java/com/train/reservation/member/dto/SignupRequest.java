package com.train.reservation.member.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 회원가입 요청 (프론트 → 서버)
 * { "loginId": "train01", "password": "1234", "name": "홍길동", "phone": "010-1234-5678" }
 *
 * 검증에 실패하면 400 INVALID_INPUT (GlobalExceptionHandler가 처리)
 */
public record SignupRequest(

		@NotBlank
		@Size(max = 50)   // member.login_id VARCHAR(50)
		String loginId,

		@NotBlank
		@Size(max = 72)   // BCrypt는 72바이트까지만 처리
		String password,

		@NotBlank
		@Size(max = 50)   // member.name VARCHAR(50)
		String name,

		@Size(max = 20)   // member.phone VARCHAR(20), 선택값
		String phone
) {
}
