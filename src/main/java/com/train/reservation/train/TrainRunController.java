package com.train.reservation.train;

import java.time.LocalDate;
import java.util.List;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.train.reservation.train.dto.TrainRunResponse;

import lombok.RequiredArgsConstructor;

/**
 * 열차 운행 API (API명세 4. 열차 조회)
 */
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class TrainRunController {

	private final TrainRunService trainRunService;

	/**
	 * 4. 열차 조회  GET /api/train-runs?departureStationId=1&arrivalStationId=4&date=2026-12-01
	 * 성공 200 [ { "trainRunId": 101, ..., "fares": [...] } ], 없으면 []
	 * date 는 2026-12-01 형식. 형식이 틀리거나 파라미터가 빠지면 400 INVALID_INPUT
	 * 파라미터 이름을 직접 적는다: STS는 -parameters 없이 컴파일해서 변수 이름을 읽을 수 없다.
	 */
	@GetMapping("/train-runs")
	public ResponseEntity<List<TrainRunResponse>> searchTrainRuns(
			@RequestParam("departureStationId") Integer departureStationId,
			@RequestParam("arrivalStationId") Integer arrivalStationId,
			@RequestParam("date") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
		return ResponseEntity.ok(trainRunService.searchTrainRuns(departureStationId, arrivalStationId, date));
	}
}
