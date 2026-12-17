package com.train.reservation.payment;

import java.util.Optional;

import org.springframework.data.repository.ListCrudRepository;

/**
 * refund 테이블 접근.
 */
public interface RefundRepository extends ListCrudRepository<Refund, Integer> {

	/** 결제의 최근 환불 (예약 상세용): SELECT * FROM refund WHERE payment_id = ? ORDER BY refund_id DESC LIMIT 1 */
	Optional<Refund> findFirstByPaymentIdOrderByRefundIdDesc(Integer paymentId);
}
