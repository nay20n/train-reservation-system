package com.train.reservation.payment;

import java.util.Optional;

import org.springframework.data.repository.ListCrudRepository;

/**
 * payment 테이블 접근.
 */
public interface PaymentRepository extends ListCrudRepository<Payment, Integer> {

	/**
	 * 예약의 결제 정보 (예약 상세용): 결제 전이면 빈 값
	 * 테이블 구조상 예약 하나에 결제가 여러 건일 수 있어서 가장 최근 결제를 읽는다.
	 * SELECT * FROM payment WHERE reservation_id = ? ORDER BY payment_id DESC LIMIT 1
	 */
	Optional<Payment> findFirstByReservationIdOrderByPaymentIdDesc(Integer reservationId);
}
