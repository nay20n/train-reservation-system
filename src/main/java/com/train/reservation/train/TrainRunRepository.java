package com.train.reservation.train;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.ListCrudRepository;
import org.springframework.data.repository.query.Param;

/**
 * train_run 테이블 접근.
 */
public interface TrainRunRepository extends ListCrudRepository<TrainRun, Integer> {

	/**
	 * 열차 조회: 그 날짜에 출발역 → 도착역 방향으로 가는 운행 (취소된 운행 제외, 출발시간 순)
	 * 출발역 정차순서 < 도착역 정차순서 조건으로 반대 방향 운행을 걸러낸다.
	 * 출발역 출발 일시가 closedUntil(지금 + 10분) 이전인 운행은 예약 마감이라 뺀다.
	 * :이름 파라미터는 @Param 으로 직접 이름을 적는다 (STS 컴파일 환경 대비).
	 */
	@Query("""
			SELECT tr.train_run_id    AS train_run_id,
			       t.train_no         AS train_no,
			       t.train_type       AS train_type,
			       dep.departure_time AS departure_time,
			       arr.arrival_time   AS arrival_time
			  FROM train_run tr
			  JOIN train t        ON t.train_id = tr.train_id
			  JOIN train_stop dep ON dep.train_run_id = tr.train_run_id AND dep.station_id = :departureStationId
			  JOIN train_stop arr ON arr.train_run_id = tr.train_run_id AND arr.station_id = :arrivalStationId
			 WHERE tr.run_date = :runDate
			   AND tr.run_status <> 'CANCELED'
			   AND dep.stop_order < arr.stop_order
			   AND TIMESTAMP(tr.run_date, dep.departure_time) > :closedUntil
			 ORDER BY dep.departure_time, tr.train_run_id
			""")
	List<TrainRunSearchRow> searchRuns(
			@Param("departureStationId") Integer departureStationId,
			@Param("arrivalStationId") Integer arrivalStationId,
			@Param("runDate") LocalDate runDate,
			@Param("closedUntil") LocalDateTime closedUntil);

	/**
	 * 예약하기: 운행 한 건을 잠그고 읽는다 (SELECT ... FOR UPDATE)
	 * 같은 운행을 예약하는 다른 요청은 이 트랜잭션이 끝날 때까지 기다린다.
	 * → 두 사람이 같은 좌석을 동시에 예약해도 한 명만 성공한다.
	 */
	@Query("SELECT * FROM train_run WHERE train_run_id = :trainRunId FOR UPDATE")
	Optional<TrainRun> findByIdForUpdate(@Param("trainRunId") Integer trainRunId);
}
