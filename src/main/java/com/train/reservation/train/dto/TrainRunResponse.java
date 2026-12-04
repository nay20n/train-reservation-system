package com.train.reservation.train.dto;

import java.time.LocalTime;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.train.reservation.train.TrainRunSearchRow;

/**
 * 열차 조회 응답 한 건 (서버 → 프론트)
 * { "trainRunId": 101, "trainNo": "KTX 001", "trainType": "KTX",
 *   "departureTime": "06:00", "arrivalTime": "08:40", "fares": [...] }
 */
public record TrainRunResponse(
		Integer trainRunId,
		String trainNo,
		String trainType,
		@JsonFormat(pattern = "HH:mm") LocalTime departureTime,
		@JsonFormat(pattern = "HH:mm") LocalTime arrivalTime,
		List<FareResponse> fares) {

	public static TrainRunResponse of(TrainRunSearchRow row, List<FareResponse> fares) {
		return new TrainRunResponse(
				row.trainRunId(),
				row.trainNo(),
				row.trainType(),
				row.departureTime(),
				row.arrivalTime(),
				fares);
	}
}
