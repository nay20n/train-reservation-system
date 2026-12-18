package com.train.reservation.train;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verifyNoInteractions;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import com.train.reservation.global.exception.BusinessException;
import com.train.reservation.global.exception.ErrorCode;
import com.train.reservation.reservation.ReservationDetailRepository;
import com.train.reservation.train.dto.SeatResponse;

/**
 * SeatService 테스트 (DB 사용 안 함)
 */
@ExtendWith(MockitoExtension.class)
class SeatServiceTest {

	@Mock
	TrainRunRepository trainRunRepository;

	@Mock
	SeatRepository seatRepository;

	@Mock
	ReservationDetailRepository reservationDetailRepository;

	@Mock
	TrainStopRepository trainStopRepository;

	@InjectMocks
	SeatService seatService;

	@Test
	@DisplayName("좌석 조회 성공: 예약된 좌석만 reserved = true, 좌석 상태는 seatStatus 로 그대로 나간다")
	void getSeats() {
		// given: 운행 101 은 열차 1번
		given(trainRunRepository.findById(101)).willReturn(Optional.of(trainRun(101, 1)));
		given(seatRepository.findByTrainIdOrderByCarNoAscSeatIdAsc(1)).willReturn(List.of(
				seat(110, 2, "1A", "일반실", "AVAILABLE"),     // 빈 좌석
				seat(111, 2, "1B", "일반실", "AVAILABLE"),     // 예약됨
				seat(112, 2, "1C", "일반실", "BROKEN"),        // 고장 (예약 아님)
				seat(113, 2, "1D", "일반실", "MAINTENANCE"))); // 점검 (예약 아님)
		given(reservationDetailRepository.findReservedSeatIds(101, 0, Integer.MAX_VALUE)).willReturn(List.of(111));

		// when
		List<SeatResponse> result = seatService.getSeats(101, null, null);

		// then
		assertThat(result).containsExactly(
				new SeatResponse(110, 2, "1A", "일반실", "AVAILABLE", false),
				new SeatResponse(111, 2, "1B", "일반실", "AVAILABLE", true),
				new SeatResponse(112, 2, "1C", "일반실", "BROKEN", false),
				new SeatResponse(113, 2, "1D", "일반실", "MAINTENANCE", false));
	}

	@Test
	@DisplayName("예약이 하나도 없으면 모든 좌석이 reserved = false")
	void getSeatsNoReservation() {
		given(trainRunRepository.findById(101)).willReturn(Optional.of(trainRun(101, 1)));
		given(seatRepository.findByTrainIdOrderByCarNoAscSeatIdAsc(1)).willReturn(List.of(
				seat(101, 1, "1A", "특실", "AVAILABLE"),
				seat(110, 2, "1A", "일반실", "AVAILABLE")));
		given(reservationDetailRepository.findReservedSeatIds(101, 0, Integer.MAX_VALUE)).willReturn(List.of());

		assertThat(seatService.getSeats(101, null, null))
				.extracting(SeatResponse::reserved)
				.containsExactly(false, false);
	}

	@Test
	@DisplayName("없는 운행이면 404 TRAIN_RUN_NOT_FOUND, 좌석은 조회하지 않는다")
	void trainRunNotFound() {
		given(trainRunRepository.findById(999)).willReturn(Optional.empty());

		assertThatThrownBy(() -> seatService.getSeats(999, null, null))
				.isInstanceOf(BusinessException.class)
				.extracting("errorCode")
				.isEqualTo(ErrorCode.TRAIN_RUN_NOT_FOUND);

		verifyNoInteractions(seatRepository, reservationDetailRepository);
	}

	@Test
	@DisplayName("구간을 보내면 정차 순서로 겹치는 예약만 본다: 대전(2) → 부산(4)")
	void getSeatsWithSection() {
		given(trainRunRepository.findById(101)).willReturn(Optional.of(trainRun(101, 1)));
		given(trainStopRepository.findByTrainRunIdAndStationId(101, 2)).willReturn(Optional.of(trainStop(2)));
		given(trainStopRepository.findByTrainRunIdAndStationId(101, 4)).willReturn(Optional.of(trainStop(4)));
		given(seatRepository.findByTrainIdOrderByCarNoAscSeatIdAsc(1)).willReturn(List.of(
				seat(110, 2, "1A", "일반실", "AVAILABLE"),
				seat(111, 2, "1B", "일반실", "AVAILABLE")));
		given(reservationDetailRepository.findReservedSeatIds(101, 2, 4)).willReturn(List.of(111));

		assertThat(seatService.getSeats(101, 2, 4))
				.extracting(SeatResponse::reserved)
				.containsExactly(false, true);
	}

	@Test
	@DisplayName("구간이 잘못되면 400 INVALID_INPUT: 한쪽만 보냄, 서지 않는 역, 출발역이 도착역보다 뒤")
	void invalidSection() {
		given(trainRunRepository.findById(101)).willReturn(Optional.of(trainRun(101, 1)));
		given(trainStopRepository.findByTrainRunIdAndStationId(101, 9)).willReturn(Optional.empty());
		given(trainStopRepository.findByTrainRunIdAndStationId(101, 4)).willReturn(Optional.of(trainStop(4)));
		given(trainStopRepository.findByTrainRunIdAndStationId(101, 2)).willReturn(Optional.of(trainStop(2)));

		for (Integer[] section : new Integer[][] { { 1, null }, { 9, 4 }, { 4, 2 } }) {
			assertThatThrownBy(() -> seatService.getSeats(101, section[0], section[1]))
					.isInstanceOf(BusinessException.class)
					.extracting("errorCode")
					.isEqualTo(ErrorCode.INVALID_INPUT);
		}
		verifyNoInteractions(seatRepository, reservationDetailRepository);
	}

	private TrainStop trainStop(int stopOrder) {
		TrainStop trainStop = org.springframework.beans.BeanUtils.instantiateClass(TrainStop.class);
		ReflectionTestUtils.setField(trainStop, "stopOrder", stopOrder);
		return trainStop;
	}

	/** 엔티티는 DB에서 읽어올 때만 만들어지므로, 테스트에서는 필드를 직접 채운다 */
	private TrainRun trainRun(int trainRunId, int trainId) {
		TrainRun trainRun = new TrainRun();
		ReflectionTestUtils.setField(trainRun, "trainRunId", trainRunId);
		ReflectionTestUtils.setField(trainRun, "trainId", trainId);
		return trainRun;
	}

	private Seat seat(int seatId, int carNo, String seatNo, String seatClass, String seatStatus) {
		Seat seat = new Seat();
		ReflectionTestUtils.setField(seat, "seatId", seatId);
		ReflectionTestUtils.setField(seat, "trainId", 1);
		ReflectionTestUtils.setField(seat, "carNo", carNo);
		ReflectionTestUtils.setField(seat, "seatNo", seatNo);
		ReflectionTestUtils.setField(seat, "seatClass", seatClass);
		ReflectionTestUtils.setField(seat, "seatStatus", seatStatus);
		return seat;
	}
}
