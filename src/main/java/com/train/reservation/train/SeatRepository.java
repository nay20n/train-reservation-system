package com.train.reservation.train;

import java.util.List;

import org.springframework.data.repository.ListCrudRepository;

/**
 * seat 테이블 접근.
 */
public interface SeatRepository extends ListCrudRepository<Seat, Integer> {

	/** 열차의 좌석 목록: SELECT * FROM seat WHERE train_id = ? ORDER BY car_no, seat_id */
	List<Seat> findByTrainIdOrderByCarNoAscSeatIdAsc(Integer trainId);
}
