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
	 * 운행에서 예약된 좌석 ID 목록 (좌석 조회용)
	 * 예약이 '예약취소'가 아니면(예약대기, 예약확정) 예약된 좌석으로 본다. 구간은 따지지 않는다.
	 * :이름 파라미터는 @Param 으로 직접 이름을 적는다 (STS 컴파일 환경 대비).
	 */
	@Query("""
			SELECT DISTINCT rd.seat_id
			  FROM reservation_detail rd
			  JOIN reservation r ON r.reservation_id = rd.reservation_id
			 WHERE rd.train_run_id = :trainRunId
			   AND r.reservation_status <> '예약취소'
			""")
	List<Integer> findReservedSeatIds(@Param("trainRunId") Integer trainRunId);

	/** 예약의 승객별 상세 (결제용): SELECT * FROM reservation_detail WHERE reservation_id = ? ORDER BY reservation_detail_id */
	List<ReservationDetail> findByReservationIdOrderByReservationDetailIdAsc(Integer reservationId);
}
