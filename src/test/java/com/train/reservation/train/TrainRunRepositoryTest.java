package com.train.reservation.train;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jdbc.test.autoconfigure.DataJdbcTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * TrainRunRepository.searchRuns 테스트 (로컬 MySQL 사용)
 *
 * 기준 데이터(db/data.sql)의 2026-12-01 운행을 사용한다.
 *   101 KTX 001 서울 06:00 → 대전 06:58/07:00 → 동대구 07:48/07:50 → 부산 08:40
 *   102 KTX 003 서울 09:00 → ... → 부산 11:40
 *   103 KTX 002 부산 07:00 → ... → 서울 09:40 (상행)
 *
 * 취소 운행 테스트만 JdbcTemplate 으로 9001번 운행을 직접 넣는다. 테스트가 끝나면 롤백되어 남지 않는다.
 */
@DataJdbcTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class TrainRunRepositoryTest {

	@Autowired
	TrainRunRepository trainRunRepository;

	@Autowired
	JdbcTemplate jdbcTemplate;

	static final LocalDate DATE = LocalDate.of(2026, 12, 1);

	/** 마감 기준 시각: 운행 전날로 두면 그날 운행이 모두 나온다 */
	static final LocalDateTime BEFORE_ALL = LocalDateTime.of(2026, 11, 30, 0, 0);

	@Test
	@DisplayName("서울 → 부산: 하행 101, 102번이 출발시간 순으로 나온다")
	void seoulToBusan() {
		List<TrainRunSearchRow> rows = trainRunRepository.searchRuns(1, 4, DATE, BEFORE_ALL);

		assertThat(rows).containsExactly(
				new TrainRunSearchRow(101, "KTX 001", "KTX", LocalTime.of(6, 0), LocalTime.of(8, 40)),
				new TrainRunSearchRow(102, "KTX 003", "KTX", LocalTime.of(9, 0), LocalTime.of(11, 40)));
	}

	@Test
	@DisplayName("대전 → 동대구: 중간역 구간이면 그 역의 출발시간, 도착역의 도착시간이 나온다")
	void middleSection() {
		List<TrainRunSearchRow> rows = trainRunRepository.searchRuns(2, 3, DATE, BEFORE_ALL);

		assertThat(rows).containsExactly(
				new TrainRunSearchRow(101, "KTX 001", "KTX", LocalTime.of(7, 0), LocalTime.of(7, 48)),
				new TrainRunSearchRow(102, "KTX 003", "KTX", LocalTime.of(10, 0), LocalTime.of(10, 48)));
	}

	@Test
	@DisplayName("부산 → 서울: 반대 방향(하행)은 빠지고 상행 103번만 나온다")
	void busanToSeoul() {
		List<TrainRunSearchRow> rows = trainRunRepository.searchRuns(4, 1, DATE, BEFORE_ALL);

		assertThat(rows).containsExactly(
				new TrainRunSearchRow(103, "KTX 002", "KTX", LocalTime.of(7, 0), LocalTime.of(9, 40)));
	}

	@Test
	@DisplayName("운행이 없는 날이면 빈 목록")
	void noRunDate() {
		assertThat(trainRunRepository.searchRuns(1, 4, LocalDate.of(2026, 12, 25), BEFORE_ALL)).isEmpty();
	}

	@Test
	@DisplayName("취소된 운행(CANCELED)은 결과에서 빠진다")
	void excludeCanceled() {
		// given: 같은 날 서울 05:00 → 부산 07:40 취소 운행 (롤백되어 남지 않음)
		jdbcTemplate.update("INSERT INTO train_run (train_run_id, train_id, run_date, run_status) VALUES (9001, 1, '2026-12-01', 'CANCELED')");
		jdbcTemplate.update("INSERT INTO train_stop (train_stop_id, train_run_id, station_id, stop_order, arrival_time, departure_time) VALUES (90011, 9001, 1, 1, NULL, '05:00')");
		jdbcTemplate.update("INSERT INTO train_stop (train_stop_id, train_run_id, station_id, stop_order, arrival_time, departure_time) VALUES (90012, 9001, 4, 2, '07:40', NULL)");

		// when
		List<TrainRunSearchRow> rows = trainRunRepository.searchRuns(1, 4, DATE, BEFORE_ALL);

		// then
		assertThat(rows).extracting(TrainRunSearchRow::trainRunId).containsExactly(101, 102);
	}

	@Test
	@DisplayName("예약 마감(출발 10분 전)이 지난 운행은 빠진다: 마감 기준이 06:00 이면 06:00 출발 101번은 제외")
	void excludeClosed() {
		List<TrainRunSearchRow> rows = trainRunRepository.searchRuns(1, 4, DATE, LocalDateTime.of(2026, 12, 1, 6, 0));

		assertThat(rows).extracting(TrainRunSearchRow::trainRunId).containsExactly(102);
	}

	@Test
	@DisplayName("예약용 잠금 조회(FOR UPDATE): 운행 101을 읽어온다, 없는 운행이면 빈 값")
	void findByIdForUpdate() {
		TrainRun trainRun = trainRunRepository.findByIdForUpdate(101).orElseThrow();

		assertThat(trainRun.getTrainId()).isEqualTo(1);
		assertThat(trainRun.getRunDate()).isEqualTo(DATE);
		assertThat(trainRunRepository.findByIdForUpdate(999999)).isEmpty();
	}
}
