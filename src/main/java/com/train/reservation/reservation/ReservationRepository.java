package com.train.reservation.reservation;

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
}
