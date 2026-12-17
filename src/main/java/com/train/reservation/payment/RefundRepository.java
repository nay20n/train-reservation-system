package com.train.reservation.payment;

import org.springframework.data.repository.ListCrudRepository;

/**
 * refund 테이블 접근.
 */
public interface RefundRepository extends ListCrudRepository<Refund, Integer> {
}
