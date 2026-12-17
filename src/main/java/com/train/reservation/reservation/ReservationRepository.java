package com.train.reservation.reservation;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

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
	 * 결제하기: 예약 한 건을 잠그고 읽는다 (SELECT ... FOR UPDATE)
	 * 같은 예약을 결제하는 다른 요청(결제 버튼 두 번 클릭 등)은 이 트랜잭션이 끝날 때까지 기다린다.
	 * → 결제가 두 번 생기지 않는다.
	 */
	@Query("SELECT * FROM reservation WHERE reservation_id = :reservationId FOR UPDATE")
	Optional<Reservation> findByIdForUpdate(@Param("reservationId") Integer reservationId);

	/**
	 * 예약의 출발 일시 = 운행 날짜 + 승객이 타는 역의 출발 시간 (결제 마감, 취소, 환불 계산용)
	 * 한 예약의 승객들은 모두 같은 운행·구간이라 예약상세 한 행만 보면 된다. 없는 예약이면 null
	 */
	@Query("""
			SELECT TIMESTAMP(tr.run_date, dep.departure_time)
			  FROM reservation_detail rd
			  JOIN train_run tr   ON tr.train_run_id = rd.train_run_id
			  JOIN train_stop dep ON dep.train_run_id = rd.train_run_id AND dep.station_id = rd.departure_station_id
			 WHERE rd.reservation_id = :reservationId
			 LIMIT 1
			""")
	LocalDateTime findDepartureAt(@Param("reservationId") Integer reservationId);

	/**
	 * 자동 취소 대상: 결제하지 않은(예약대기) 예약 중 출발 일시가 closedUntil 이전인 예약 ID
	 * closedUntil = 지금 + 10분 → 출발 10분 전이 지난 예약
	 */
	@Query("""
			SELECT DISTINCT r.reservation_id
			  FROM reservation r
			  JOIN reservation_detail rd ON rd.reservation_id = r.reservation_id
			  JOIN train_run tr          ON tr.train_run_id = rd.train_run_id
			  JOIN train_stop dep        ON dep.train_run_id = rd.train_run_id AND dep.station_id = rd.departure_station_id
			 WHERE r.reservation_status = '예약대기'
			   AND TIMESTAMP(tr.run_date, dep.departure_time) <= :closedUntil
			""")
	List<Integer> findExpiredPendingIds(@Param("closedUntil") LocalDateTime closedUntil);

	/**
	 * 예약 요약 조회의 공통 부분 (내 예약 목록, 예약 상세가 같이 쓴다). 예약 1건 = 1행
	 * 한 예약의 승객들은 모두 같은 운행·구간이라 운행, 역 정보는 예약상세 어느 행에서 읽어도 같다.
	 * 출발시간은 출발역 정차정보의 departure_time, 도착시간은 도착역 정차정보의 arrival_time
	 * WHERE 조건만 다르고 나머지는 같아서 문자열로 나눠 두고 이어 붙인다.
	 */
	String SUMMARY_SELECT = """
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
			""";

	String SUMMARY_GROUP_BY = """
			 GROUP BY r.reservation_id, r.reservation_code, r.reservation_status, r.reservation_date,
			          t.train_no, tr.run_date, ds.station_name, dep.departure_time, ars.station_name, arr.arrival_time
			""";

	/**
	 * 8. 내 예약 목록: 회원의 예약을 최근 예약 순으로, 예약 1건당 1행
	 * 취소된 예약도 상태(예약취소)와 함께 나온다.
	 */
	@Query(SUMMARY_SELECT
			+ " WHERE r.member_id = :memberId "
			+ SUMMARY_GROUP_BY
			+ " ORDER BY r.reservation_date DESC, r.reservation_id DESC")
	List<ReservationSummaryRow> findSummariesByMemberId(@Param("memberId") Integer memberId);

	/**
	 * 9. 예약 상세의 윗부분(예약번호, 열차, 구간)
	 * 그 회원의 예약일 때만 나온다. 없는 예약이거나 다른 회원의 예약이면 빈 값
	 */
	@Query(SUMMARY_SELECT
			+ " WHERE r.reservation_id = :reservationId AND r.member_id = :memberId "
			+ SUMMARY_GROUP_BY)
	Optional<ReservationSummaryRow> findSummaryByIdAndMemberId(
			@Param("reservationId") Integer reservationId, @Param("memberId") Integer memberId);

	/**
	 * 9. 예약 상세의 승객 목록: 승객 이름, 좌석, 예약 당시 운임, 승차권 상태 (예약상세 순서대로)
	 * 승차권은 결제해야 생기므로 LEFT JOIN → 결제 전이면 ticket_status 가 null
	 */
	@Query("""
			SELECT p.passenger_name   AS passenger_name,
			       s.car_no           AS car_no,
			       s.seat_no          AS seat_no,
			       s.seat_class       AS seat_class,
			       rd.fare_amount     AS fare_amount,
			       tk.ticket_status   AS ticket_status
			  FROM reservation_detail rd
			  JOIN passenger p    ON p.passenger_id = rd.passenger_id
			  JOIN seat s         ON s.seat_id = rd.seat_id
			  LEFT JOIN ticket tk ON tk.reservation_detail_id = rd.reservation_detail_id
			 WHERE rd.reservation_id = :reservationId
			 ORDER BY rd.reservation_detail_id
			""")
	List<ReservationPassengerRow> findPassengers(@Param("reservationId") Integer reservationId);
}
