package com.train.reservation.train;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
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
	 * 5. 좌석 조회  GET /api/train-runs/{trainRunId}/seats
	 * 성공 200 [ { "seatId": 301, "carNo": 3, "seatNo": "1A", "seatClass": "일반실", "reserved": false }, ... ]
	 * 없는 운행이면 404 TRAIN_RUN_NOT_FOUND
	 * 파라미터 이름을 직접 적는다: STS는 -parameters 없이 컴파일해서 변수 이름을 읽을 수 없다.
	 */
	@GetMapping("/train-runs/{trainRunId}/seats")
	public ResponseEntity<List<SeatResponse>> getSeats(@PathVariable("trainRunId") Integer trainRunId) {
		return ResponseEntity.ok(seatService.getSeats(trainRunId));
	}
}
