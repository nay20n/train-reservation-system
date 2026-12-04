package com.train.reservation.station;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jdbc.test.autoconfigure.DataJdbcTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;

/**
 * StationRepository 테스트 (로컬 MySQL 사용)
 * 기준 데이터(db/data.sql)의 역 4개(서울, 대전, 동대구, 부산)가 들어 있다고 보고 확인한다.
 */
@DataJdbcTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class StationRepositoryTest {

	@Autowired
	StationRepository stationRepository;

	@Test
	@DisplayName("역 목록은 역 ID 순서로 나오고, 기준 데이터 4개 역이 들어 있다")
	void findAllByOrderByStationIdAsc() {
		// when
		List<Station> stations = stationRepository.findAllByOrderByStationIdAsc();

		// then: ID 오름차순
		List<Integer> ids = stations.stream().map(Station::getStationId).toList();
		assertThat(ids).isSorted();

		// 기준 데이터
		assertThat(stations)
				.extracting(Station::getStationId, Station::getStationName)
				.contains(
						tuple(1, "서울"),
						tuple(2, "대전"),
						tuple(3, "동대구"),
						tuple(4, "부산"));
	}
}
