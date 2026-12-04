package com.train.reservation.station.dto;

import com.train.reservation.station.Station;

/**
 * 역 목록 응답 한 건 (서버 → 프론트)
 * { "stationId": 1, "stationName": "서울" }
 */
public record StationResponse(Integer stationId, String stationName) {

	public static StationResponse from(Station station) {
		return new StationResponse(station.getStationId(), station.getStationName());
	}
}
