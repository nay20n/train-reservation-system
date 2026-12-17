package com.train.reservation.train;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verifyNoInteractions;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import com.train.reservation.global.exception.BusinessException;
import com.train.reservation.global.exception.ErrorCode;
import com.train.reservation.train.dto.FareResponse;
import com.train.reservation.train.dto.TrainRunResponse;

/**
 * TrainRunService 테스트 (DB 사용 안 함)
 */
@ExtendWith(MockitoExtension.class)
class TrainRunServiceTest {

	@Mock
	TrainRunRepository trainRunRepository;

	@Mock
	FareRepository fareRepository;

	@InjectMocks
	TrainRunService trainRunService;

	static final LocalDate DATE = LocalDate.of(2026, 12, 1);

	@Test
	@DisplayName("열차 조회 성공: 모든 운행에 같은 구간 운임을 붙이고, 금액의 소수점(.00)을 없앤다")
	void searchSuccess() {
		// given
		given(trainRunRepository.searchRuns(eq(1), eq(4), eq(DATE), any())).willReturn(List.of(
				new TrainRunSearchRow(101, "KTX 001", "KTX", LocalTime.of(6, 0), LocalTime.of(8, 40)),
				new TrainRunSearchRow(102, "KTX 003", "KTX", LocalTime.of(9, 0), LocalTime.of(11, 40))));
		given(fareRepository.findByDepartureStationIdAndArrivalStationIdOrderByFareAmountAsc(1, 4)).willReturn(List.of(
				fare("일반실", "59800.00"),
				fare("특실", "83700.00")));

		// when
		List<TrainRunResponse> result = trainRunService.searchTrainRuns(1, 4, DATE);

		// then
		assertThat(result).hasSize(2);

		TrainRunResponse first = result.get(0);
		assertThat(first.trainRunId()).isEqualTo(101);
		assertThat(first.trainNo()).isEqualTo("KTX 001");
		assertThat(first.trainType()).isEqualTo("KTX");
		assertThat(first.departureTime()).isEqualTo(LocalTime.of(6, 0));
		assertThat(first.arrivalTime()).isEqualTo(LocalTime.of(8, 40));

		// 59800.00 → 59800 (scale 0): JSON 으로는 59800 으로 나간다
		assertThat(first.fares()).containsExactly(
				new FareResponse("일반실", new BigDecimal("59800")),
				new FareResponse("특실", new BigDecimal("83700")));

		assertThat(result.get(1).trainRunId()).isEqualTo(102);
		assertThat(result.get(1).fares()).isEqualTo(first.fares());
	}

	@Test
	@DisplayName("운행이 없으면 빈 목록이고, 운임은 조회하지 않는다")
	void searchEmpty() {
		given(trainRunRepository.searchRuns(eq(1), eq(4), eq(DATE), any())).willReturn(List.of());

		List<TrainRunResponse> result = trainRunService.searchTrainRuns(1, 4, DATE);

		assertThat(result).isEmpty();
		verifyNoInteractions(fareRepository);
	}

	@Test
	@DisplayName("출발역과 도착역이 같으면 400 SAME_STATION, DB는 조회하지 않는다")
	void sameStation() {
		assertThatThrownBy(() -> trainRunService.searchTrainRuns(1, 1, DATE))
				.isInstanceOf(BusinessException.class)
				.extracting("errorCode")
				.isEqualTo(ErrorCode.SAME_STATION);

		verifyNoInteractions(trainRunRepository, fareRepository);
	}

	/** Fare 는 DB에서 읽어올 때만 만들어지므로, 테스트에서는 필드를 직접 채운다 */
	private Fare fare(String seatClass, String amount) {
		Fare fare = new Fare();
		ReflectionTestUtils.setField(fare, "departureStationId", 1);
		ReflectionTestUtils.setField(fare, "arrivalStationId", 4);
		ReflectionTestUtils.setField(fare, "seatClass", seatClass);
		ReflectionTestUtils.setField(fare, "fareAmount", new BigDecimal(amount));
		return fare;
	}
}
