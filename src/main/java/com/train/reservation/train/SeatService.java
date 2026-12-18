package com.train.reservation.train;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.train.reservation.global.exception.BusinessException;
import com.train.reservation.global.exception.ErrorCode;
import com.train.reservation.reservation.ReservationDetailRepository;
import com.train.reservation.train.dto.SeatResponse;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class SeatService {

	private final TrainRunRepository trainRunRepository;
	private final SeatRepository seatRepository;
	private final ReservationDetailRepository reservationDetailRepository;
	private final TrainStopRepository trainStopRepository;

	/**
	 * 좌석 조회
	 * 1. 없는 운행이면 404 TRAIN_RUN_NOT_FOUND
	 * 2. 그 운행 열차의 좌석 목록 (호차, 좌석 ID 순)
	 * 3. 승객이 타는 구간(출발역 → 도착역)과 겹치게 예약된 좌석은 reserved = true
	 *    구간을 안 보내면 운행 전체 구간 기준 (어느 구간이든 예약돼 있으면 true)
	 *    운행이 서지 않는 역이거나 출발역이 도착역보다 뒤면 400 INVALID_INPUT
	 *    좌석 자체 상태(고장, 점검)는 seatStatus 로 따로 내보낸다.
	 */
	@Transactional(readOnly = true)
	public List<SeatResponse> getSeats(Integer trainRunId, Integer departureStationId, Integer arrivalStationId) {
		TrainRun trainRun = trainRunRepository.findById(trainRunId)
				.orElseThrow(() -> new BusinessException(ErrorCode.TRAIN_RUN_NOT_FOUND));

		// 구간의 정차 순서. 구간이 없으면 0 → 최대값으로 운행 전체와 비교한다.
		int departureOrder = 0;
		int arrivalOrder = Integer.MAX_VALUE;
		if (departureStationId != null || arrivalStationId != null) {
			if (departureStationId == null || arrivalStationId == null) {
				throw new BusinessException(ErrorCode.INVALID_INPUT);
			}
			departureOrder = stopOrder(trainRunId, departureStationId);
			arrivalOrder = stopOrder(trainRunId, arrivalStationId);
			if (departureOrder >= arrivalOrder) {
				throw new BusinessException(ErrorCode.INVALID_INPUT);
			}
		}

		Set<Integer> reservedSeatIds = new HashSet<>(
				reservationDetailRepository.findReservedSeatIds(trainRunId, departureOrder, arrivalOrder));

		return seatRepository.findByTrainIdOrderByCarNoAscSeatIdAsc(trainRun.getTrainId()).stream()
				.map(seat -> SeatResponse.of(seat, reservedSeatIds.contains(seat.getSeatId())))
				.toList();
	}

	/** 운행에서 그 역의 정차 순서. 서지 않는 역이면 400 INVALID_INPUT */
	private int stopOrder(Integer trainRunId, Integer stationId) {
		return trainStopRepository.findByTrainRunIdAndStationId(trainRunId, stationId)
				.orElseThrow(() -> new BusinessException(ErrorCode.INVALID_INPUT))
				.getStopOrder();
	}
}
