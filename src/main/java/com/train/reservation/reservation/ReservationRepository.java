package com.train.reservation.reservation;

import java.util.List;

import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.ListCrudRepository;
import org.springframework.data.repository.query.Param;

/**
 * reservation 테이블 접근.
 */
public interface ReservationRepository extends ListCrudRepository<Reservation, Integer> {

	/**
	 * 그날의 마지막 예약번호 (예약번호 순번 계산용)
	 * 예) prefix 'R20261201-' → 'R20261201-0007', 그날 예약이 없으면 null
	 * 순번이 4자리로 맞춰져 있어서 문자열 MAX 가 곧 가장 큰 순번이다.
	 */
	@Query("""
			SELECT MAX(reservation_code)
			  FROM reservation
			 WHERE reservation_code LIKE CONCAT(:prefix, '%')
			""")
	String findMaxReservationCode(@Param("prefix") String prefix);

	/**
	 * 내 예약 목록: 회원의 예약을 최근 예약 순으로, 예약 1건당 1행
	 * 한 예약의 승객들은 모두 같은 운행·구간이라 운행, 역 정보는 예약상세 어느 행에서 읽어도 같다.
	 * 출발시간은 출발역 정차정보의 departure_time, 도착시간은 도착역 정차정보의 arrival_time
	 * 취소된 예약도 상태(예약취소)와 함께 나온다.
	 */
	@Query("""
			SELECT r.reservation_id       AS reservation_id,
			       r.reservation_code     AS reservation_code,
			       r.reservation_status   AS reservation_status,
			       t.train_no             AS train_no,
			       tr.run_date            AS run_date,
			       ds.station_name        AS departure_station_name,
			       dep.departure_time     AS departure_time,
			       ars.station_name       AS arrival_station_name,
			       arr.arrival_time       AS arrival_time,
			       COUNT(*)               AS passenger_count,
			       SUM(rd.fare_amount)    AS total_amount
			  FROM reservation r
			  JOIN reservation_detail rd ON rd.reservation_id = r.reservation_id
			  JOIN train_run tr          ON tr.train_run_id = rd.train_run_id
			  JOIN train t               ON t.train_id = tr.train_id
			  JOIN station ds            ON ds.station_id = rd.departure_station_id
			  JOIN station ars           ON ars.station_id = rd.arrival_station_id
			  JOIN train_stop dep        ON dep.train_run_id = rd.train_run_id AND dep.station_id = rd.departure_station_id
			  JOIN train_stop arr        ON arr.train_run_id = rd.train_run_id AND arr.station_id = rd.arrival_station_id
			 WHERE r.member_id = :memberId
			 GROUP BY r.reservation_id, r.reservation_code, r.reservation_status, r.reservation_date,
			          t.train_no, tr.run_date, ds.station_name, dep.departure_time, ars.station_name, arr.arrival_time
			 ORDER BY r.reservation_date DESC, r.reservation_id DESC
			""")
	List<ReservationSummaryRow> findSummariesByMemberId(@Param("memberId") Integer memberId);
}
