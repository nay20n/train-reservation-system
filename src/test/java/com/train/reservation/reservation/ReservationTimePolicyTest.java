package com.train.reservation.reservation;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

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

	@ParameterizedTest(name = "출발 {0}시간 전 취소 → {1}% 환불")
	@CsvSource({
			"240, 100",   // 10일 전
			"168, 100",   // 딱 7일 전
			"167, 50",    // 7일 전 조금 안 됨
			"96, 50",     // 딱 4일 전
			"95, 20",
			"48, 20",     // 딱 2일 전
			"47, 0",
			"1, 0"        // 출발 1시간 전: 취소는 되지만 환불 0원
	})
	@DisplayName("환불 비율: 7일 이상 100%, 4일 이상 50%, 2일 이상 20%, 2일 미만 0%")
	void refundRate(long hoursBefore, int expectedRate) {
		assertThat(ReservationTimePolicy.refundRate(DEPARTURE, DEPARTURE.minusHours(hoursBefore)))
				.isEqualTo(expectedRate);
	}

	@Test
	@DisplayName("환불 금액: 결제 금액 × 비율, 원 단위 아래는 버림")
	void refundAmount() {
		BigDecimal paid = new BigDecimal("119601.00");

		assertThat(ReservationTimePolicy.refundAmount(paid, DEPARTURE, DEPARTURE.minusDays(8))).isEqualByComparingTo("119601");
		assertThat(ReservationTimePolicy.refundAmount(paid, DEPARTURE, DEPARTURE.minusDays(5))).isEqualByComparingTo("59800");
		assertThat(ReservationTimePolicy.refundAmount(paid, DEPARTURE, DEPARTURE.minusDays(3))).isEqualByComparingTo("23920");
		assertThat(ReservationTimePolicy.refundAmount(paid, DEPARTURE, DEPARTURE.minusDays(1))).isEqualByComparingTo("0");
	}

	@Test
	@DisplayName("마감 기준 시각 = 지금 + 10분")
	void closedUntil() {
		assertThat(ReservationTimePolicy.closedUntil(DEPARTURE)).isEqualTo(DEPARTURE.plusMinutes(10));
	}
}
