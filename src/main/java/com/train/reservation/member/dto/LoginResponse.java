package com.train.reservation.member.dto;

/**
 * 로그인 응답 (서버 → 프론트)
 * { "memberId": 1, "name": "홍길동" }
 */
public record LoginResponse(Integer memberId, String name) {
}
