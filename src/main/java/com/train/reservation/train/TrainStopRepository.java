package com.train.reservation.train;

import java.util.Optional;

import org.springframework.data.repository.ListCrudRepository;

/**
 * train_stop 테이블 접근.
 */
public interface TrainStopRepository extends ListCrudRepository<TrainStop, Integer> {

	/** 운행이 그 역에 서는지: SELECT * FROM train_stop WHERE train_run_id = ? AND station_id = ? */
	Optional<TrainStop> findByTrainRunIdAndStationId(Integer trainRunId, Integer stationId);
}
