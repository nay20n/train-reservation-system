package com.train.reservation.reservation;

import java.util.List;

import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.ListCrudRepository;
import org.springframework.data.repository.query.Param;

/**
 * reservation_detail 테이블 접근.
 */
public interface ReservationDetailRepository extends ListCrudRepository<ReservationDetail, Integer> {

	/**
	 * 구간(정차 순서 departureOrder → arrivalOrder)과 겹치게 예약된 좌석 ID 목록 (좌석 조회, 예약하기)
	 * 예약이 '예약취소'가 아니면(예약대기, 예약확정) 예약된 좌석으로 본다.
	 *
	 * 두 구간이 겹치는 조건: 기존 탑승 순서 < 새 하차 순서 AND 기존 하차 순서 > 새 탑승 순서
	 *   예) 서울(1)→대전(2) 예약이 있을 때 대전(2)→부산(4)은 안 겹침 → 같은 좌석 예약 가능
	 *       서울(1)→동대구(3) 예약이 있을 때 대전(2)→부산(4)은 겹침 → 예약 불가
	 * 예약상세의 탑승역·하차역을 train_stop 과 조인해서 정차 순서로 비교한다.
	 * :이름 파라미터는 @Param 으로 직접 이름을 적는다 (STS 컴파일 환경 대비).
	 */
	@Query("""
			SELECT DISTINCT rd.seat_id
			  FROM reservation_detail rd
			  JOIN reservation r   ON r.reservation_id = rd.reservation_id
			  JOIN train_stop dep  ON dep.train_run_id = rd.train_run_id AND dep.station_id = rd.departure_station_id
			  JOIN train_stop arr  ON arr.train_run_id = rd.train_run_id AND arr.station_id = rd.arrival_station_id
			 WHERE rd.train_run_id = :trainRunId
			   AND r.reservation_status <> '예약취소'
			   AND dep.stop_order < :arrivalOrder
			   AND arr.stop_order > :departureOrder
			""")
	List<Integer> findReservedSeatIds(@Param("trainRunId") Integer trainRunId,
			@Param("departureOrder") int departureOrder, @Param("arrivalOrder") int arrivalOrder);

	/** 예약의 승객별 상세 (결제용): SELECT * FROM reservation_detail WHERE reservation_id = ? ORDER BY reservation_detail_id */
	List<ReservationDetail> findByReservationIdOrderByReservationDetailIdAsc(Integer reservationId);
}
