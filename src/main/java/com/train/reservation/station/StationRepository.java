package com.train.reservation.station;

import java.util.List;

import org.springframework.data.repository.ListCrudRepository;

/**
 * station 테이블 접근.
 */
public interface StationRepository extends ListCrudRepository<Station, Integer> {

	/** 역 목록: SELECT * FROM station ORDER BY station_id */
	List<Station> findAllByOrderByStationIdAsc();
}
