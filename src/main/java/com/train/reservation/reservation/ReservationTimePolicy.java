package com.train.reservation.reservation;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDateTime;

/**
 * 출발 일시 기준 시간 정책 (API명세 '공통 > 시간 정책')
 * 출발 일시 = 운행 날짜(train_run.run_date) + 승객이 타는 역의 출발 시간(train_stop.departure_time)
 *
 * - 예약·결제: 출발 10분 전까지 (그 뒤로는 409 RESERVATION_CLOSED, 결제 안 한 예약대기는 자동 취소)
 * - 취소: 출발 전까지 (출발 후에는 409 ALREADY_DEPARTED)
 * - 환불: 출발까지 남은 시간 7일 이상 100%, 4일 이상 50%, 2일 이상 20%, 2일 미만 0%
 *
 * DB나 다른 객체 없이 시간만 보고 판단해서 테스트하기 쉽도록 static 메서드로 둔다.
 */
public final class ReservationTimePolicy {

	/** 예약·결제 마감: 출발 10분 전 */
	public static final Duration CLOSE_BEFORE_DEPARTURE = Duration.ofMinutes(10);

	private ReservationTimePolicy() {
	}

	/** 예약·결제 마감이 지났는지 (출발 10분 전 이후면 true) */
	public static boolean isClosed(LocalDateTime departureAt, LocalDateTime now) {
		return !now.isBefore(departureAt.minus(CLOSE_BEFORE_DEPARTURE));
	}

	/** 열차가 이미 출발했는지 (출발 시각 이후면 true) */
	public static boolean isDeparted(LocalDateTime departureAt, LocalDateTime now) {
		return !now.isBefore(departureAt);
	}

	/** 이 시각까지 출발하는 운행은 예약·결제 마감 (열차 조회, 자동 취소 기준) */
	public static LocalDateTime closedUntil(LocalDateTime now) {
		return now.plus(CLOSE_BEFORE_DEPARTURE);
	}

	/** 출발까지 남은 시간에 따른 환불 비율 (%) */
	public static int refundRate(LocalDateTime departureAt, LocalDateTime now) {
		Duration remaining = Duration.between(now, departureAt);
		if (remaining.compareTo(Duration.ofDays(7)) >= 0) {
			return 100;
		}
		if (remaining.compareTo(Duration.ofDays(4)) >= 0) {
			return 50;
		}
		if (remaining.compareTo(Duration.ofDays(2)) >= 0) {
			return 20;
		}
		return 0;
	}

	/** 환불 금액 = 결제 금액 × 환불 비율, 원 단위 아래는 버린다 */
	public static BigDecimal refundAmount(BigDecimal paymentAmount, LocalDateTime departureAt, LocalDateTime now) {
		return paymentAmount
				.multiply(BigDecimal.valueOf(refundRate(departureAt, now)))
				.divide(BigDecimal.valueOf(100), 0, RoundingMode.DOWN);
	}
}
