package com.train.reservation.train;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.train.reservation.global.exception.BusinessException;
import com.train.reservation.global.exception.ErrorCode;
import com.train.reservation.reservation.ReservationTimePolicy;
import com.train.reservation.train.dto.FareResponse;
import com.train.reservation.train.dto.TrainRunResponse;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class TrainRunService {

	private final TrainRunRepository trainRunRepository;
	private final FareRepository fareRepository;

	/**
	 * 열차 조회
	 * 1. 출발역 = 도착역이면 400 SAME_STATION
	 * 2. 그 날짜, 그 방향 운행 조회 (없으면 빈 목록). 출발 10분 전이 지난 운행은 예약 마감이라 뺀다.
	 * 3. 운임은 구간 + 등급으로 정해지므로 한 번만 조회해서 모든 운행에 붙인다
	 */
	@Transactional(readOnly = true)
	public List<TrainRunResponse> searchTrainRuns(Integer departureStationId, Integer arrivalStationId, LocalDate date) {
		if (departureStationId.equals(arrivalStationId)) {
			throw new BusinessException(ErrorCode.SAME_STATION);
		}

		List<TrainRunSearchRow> rows = trainRunRepository.searchRuns(departureStationId, arrivalStationId, date,
				ReservationTimePolicy.closedUntil(LocalDateTime.now()));
		if (rows.isEmpty()) {
			return List.of();
		}

		List<FareResponse> fares = fareRepository
				.findByDepartureStationIdAndArrivalStationIdOrderByFareAmountAsc(departureStationId, arrivalStationId)
				.stream()
				.map(FareResponse::from)
				.toList();

		return rows.stream()
				.map(row -> TrainRunResponse.of(row, fares))
				.toList();
	}
}
