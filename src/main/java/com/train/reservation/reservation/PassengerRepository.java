package com.train.reservation.reservation;

import org.springframework.data.repository.ListCrudRepository;

/**
 * passenger 테이블 접근.
 */
public interface PassengerRepository extends ListCrudRepository<Passenger, Integer> {
}
