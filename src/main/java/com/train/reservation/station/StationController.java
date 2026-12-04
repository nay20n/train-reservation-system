package com.train.reservation.station;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.train.reservation.station.dto.StationResponse;

import lombok.RequiredArgsConstructor;

/**
 * 역 API (API명세 3. 역 목록)
 */
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class StationController {

	private final StationService stationService;

	/**
	 * 3. 역 목록  GET /api/stations
	 * 성공 200 [ { "stationId": 1, "stationName": "서울" }, ... ]
	 */
	@GetMapping("/stations")
	public ResponseEntity<List<StationResponse>> getStations() {
		return ResponseEntity.ok(stationService.getStations());
	}
}
