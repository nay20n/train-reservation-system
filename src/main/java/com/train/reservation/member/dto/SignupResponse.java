package com.train.reservation.member.dto;

/**
 * 회원가입 응답 (서버 → 프론트)
 * { "memberId": 1 }
 */
public record SignupResponse(Integer memberId) {
}
