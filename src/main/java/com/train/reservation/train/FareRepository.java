package com.train.reservation.train;

import java.util.List;

import org.springframework.data.repository.ListCrudRepository;

/**
 * fare 테이블 접근.
 */
public interface FareRepository extends ListCrudRepository<Fare, Integer> {

	/** 구간 운임: 금액 순 (일반실 → 특실) */
	List<Fare> findByDepartureStationIdAndArrivalStationIdOrderByFareAmountAsc(
			Integer departureStationId, Integer arrivalStationId);
}
