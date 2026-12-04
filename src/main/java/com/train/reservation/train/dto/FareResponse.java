package com.train.reservation.train.dto;

import java.math.BigDecimal;
import java.math.RoundingMode;

import com.train.reservation.train.Fare;

/**
 * 열차 조회 응답의 운임 한 건
 * { "seatClass": "일반실", "fareAmount": 59800 }
 */
public record FareResponse(String seatClass, BigDecimal fareAmount) {

	/** DB 값 59800.00 → 59800 (원화라 소수점이 없음) */
	public static FareResponse from(Fare fare) {
		return new FareResponse(fare.getSeatClass(), fare.getFareAmount().setScale(0, RoundingMode.HALF_UP));
	}
}
