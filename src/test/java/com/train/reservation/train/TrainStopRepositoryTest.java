package com.train.reservation.train;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Optional;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jdbc.test.autoconfigure.DataJdbcTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;

/**
 * TrainStopRepository 테스트 (로컬 MySQL 사용)
 * 기준 데이터(db/data.sql): 운행 101 서울(1) → 대전(2) → 동대구(3) → 부산(4), 정차순서 1~4
 */
@DataJdbcTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class TrainStopRepositoryTest {

	@Autowired
	TrainStopRepository trainStopRepository;

	@Test
	@DisplayName("운행 101의 부산역 정차정보: 정차순서 4")
	void findByTrainRunIdAndStationId() {
		Optional<TrainStop> stop = trainStopRepository.findByTrainRunIdAndStationId(101, 4);

		assertThat(stop).isPresent();
		assertThat(stop.get().getStopOrder()).isEqualTo(4);
	}

	@Test
	@DisplayName("운행이 서지 않는 역이면 빈 값")
	void stationNotOnRoute() {
		assertThat(trainStopRepository.findByTrainRunIdAndStationId(101, 999)).isEmpty();
	}
}
