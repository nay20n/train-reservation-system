package com.train.reservation.train;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.train.reservation.train.dto.SeatResponse;

import lombok.RequiredArgsConstructor;

/**
 * 좌석 API (API명세 5. 좌석 조회)
 */
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class SeatController {

	private final SeatService seatService;

	/**
	 * 5. 좌석 조회  GET /api/train-runs/{trainRunId}/seats?departureStationId=1&arrivalStationId=2
	 * 성공 200 [ { "seatId": 301, "carNo": 3, "seatNo": "1A", "seatClass": "일반실", "reserved": false }, ... ]
	 * reserved 는 이 구간과 겹치게 예약된 좌석이면 true (구간을 안 보내면 운행 전체 기준)
	 * 없는 운행이면 404 TRAIN_RUN_NOT_FOUND, 구간이 잘못되면 400 INVALID_INPUT
	 * 파라미터 이름을 직접 적는다: STS는 -parameters 없이 컴파일해서 변수 이름을 읽을 수 없다.
	 */
	@GetMapping("/train-runs/{trainRunId}/seats")
	public ResponseEntity<List<SeatResponse>> getSeats(@PathVariable("trainRunId") Integer trainRunId,
			@RequestParam(name = "departureStationId", required = false) Integer departureStationId,
			@RequestParam(name = "arrivalStationId", required = false) Integer arrivalStationId) {
		return ResponseEntity.ok(seatService.getSeats(trainRunId, departureStationId, arrivalStationId));
	}
}
