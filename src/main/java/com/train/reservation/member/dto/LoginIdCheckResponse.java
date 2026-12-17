package com.train.reservation.member.dto;

/**
 * 아이디 중복 확인 응답 (서버 → 프론트)
 * { "available": true }  사용할 수 있으면 true, 이미 있는 아이디면 false
 */
public record LoginIdCheckResponse(boolean available) {
}
