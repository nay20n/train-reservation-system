package com.train.reservation.reservation;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * ReservationTimePolicy 테스트 (DB, 스프링 사용 안 함)
 * 기준 출발 일시: 2026-12-31 06:00
 */
class ReservationTimePolicyTest {

	static final LocalDateTime DEPARTURE = LocalDateTime.of(2026, 12, 31, 6, 0);

	@Test
	@DisplayName("예약·결제 마감: 출발 10분 전(05:50)부터 마감")
	void isClosed() {
		assertThat(ReservationTimePolicy.isClosed(DEPARTURE, DEPARTURE.minusMinutes(11))).isFalse();
		assertThat(ReservationTimePolicy.isClosed(DEPARTURE, DEPARTURE.minusMinutes(10).minusSeconds(1))).isFalse();
		assertThat(ReservationTimePolicy.isClosed(DEPARTURE, DEPARTURE.minusMinutes(10))).isTrue();
		assertThat(ReservationTimePolicy.isClosed(DEPARTURE, DEPARTURE.plusHours(1))).isTrue();
	}

	@Test
	@DisplayName("출발 여부: 출발 시각(06:00)부터 출발한 것으로 본다")
	void isDeparted() {
		assertThat(ReservationTimePolicy.isDeparted(DEPARTURE, DEPARTURE.minusSeconds(1))).isFalse();
		assertThat(ReservationTimePolicy.isDeparted(DEPARTURE, DEPARTURE)).isTrue();
	}

	@Test
	@DisplayName("마감 기준 시각 = 지금 + 10분")
	void closedUntil() {
		assertThat(ReservationTimePolicy.closedUntil(DEPARTURE)).isEqualTo(DEPARTURE.plusMinutes(10));
	}
}
