package com.train.reservation.train;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jdbc.test.autoconfigure.DataJdbcTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;

/**
 * FareRepository 테스트 (로컬 MySQL 사용)
 * 기준 데이터(db/data.sql)의 운임이 들어 있다고 보고 확인한다.
 */
@DataJdbcTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class FareRepositoryTest {

	@Autowired
	FareRepository fareRepository;

	@Test
	@DisplayName("서울 → 부산 운임: 일반실 59800, 특실 83700 순서")
	void findSeoulToBusan() {
		List<Fare> fares = fareRepository.findByDepartureStationIdAndArrivalStationIdOrderByFareAmountAsc(1, 4);

		assertThat(fares).extracting(Fare::getSeatClass).containsExactly("일반실", "특실");
		// DECIMAL(10,2) 라서 59800.00 으로 읽힌다 → 금액 비교는 isEqualByComparingTo (소수점 자리 무시)
		assertThat(fares.get(0).getFareAmount()).isEqualByComparingTo(new BigDecimal("59800"));
		assertThat(fares.get(1).getFareAmount()).isEqualByComparingTo(new BigDecimal("83700"));
	}

	@Test
	@DisplayName("운임은 방향별로 따로 있다: 부산 → 서울도 조회된다")
	void findBusanToSeoul() {
		List<Fare> fares = fareRepository.findByDepartureStationIdAndArrivalStationIdOrderByFareAmountAsc(4, 1);

		assertThat(fares).extracting(Fare::getSeatClass).containsExactly("일반실", "특실");
	}

	@Test
	@DisplayName("없는 구간이면 빈 목록")
	void findNoFare() {
		assertThat(fareRepository.findByDepartureStationIdAndArrivalStationIdOrderByFareAmountAsc(1, 1)).isEmpty();
	}
}
