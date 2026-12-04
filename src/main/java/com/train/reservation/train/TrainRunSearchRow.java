package com.train.reservation.train;

import java.time.LocalTime;

/**
 * 열차 조회 쿼리 결과 한 행 (TrainRunRepository.searchRuns)
 * departureTime: 출발역에서 출발하는 시간, arrivalTime: 도착역에 도착하는 시간
 */
public record TrainRunSearchRow(
		Integer trainRunId,
		String trainNo,
		String trainType,
		LocalTime departureTime,
		LocalTime arrivalTime) {
}
