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

	/**
	 * 좌석 조회
	 * 1. 없는 운행이면 404 TRAIN_RUN_NOT_FOUND
	 * 2. 그 운행 열차의 좌석 목록 (호차, 좌석 ID 순)
	 * 3. 이 운행에서 이미 예약된 좌석은 reserved = true
	 *    좌석 자체 상태(고장, 점검)는 seatStatus 로 따로 내보낸다.
	 */
	@Transactional(readOnly = true)
	public List<SeatResponse> getSeats(Integer trainRunId) {
		TrainRun trainRun = trainRunRepository.findById(trainRunId)
				.orElseThrow(() -> new BusinessException(ErrorCode.TRAIN_RUN_NOT_FOUND));

		Set<Integer> reservedSeatIds = new HashSet<>(reservationDetailRepository.findReservedSeatIds(trainRunId));

		return seatRepository.findByTrainIdOrderByCarNoAscSeatIdAsc(trainRun.getTrainId()).stream()
				.map(seat -> SeatResponse.of(seat, reservedSeatIds.contains(seat.getSeatId())))
				.toList();
	}
}
