package com.train.reservation.station;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import com.train.reservation.station.dto.StationResponse;

/**
 * StationService 테스트 (DB 사용 안 함)
 * Repository 는 가짜(@Mock)라서 given(...) 으로 정해준 값만 돌려준다.
 */
@ExtendWith(MockitoExtension.class)
class StationServiceTest {

	@Mock
	StationRepository stationRepository;

	@InjectMocks
	StationService stationService;

	@Test
	@DisplayName("역 목록: 역 ID와 이름만 담아서 Repository가 준 순서대로 돌려준다")
	void getStations() {
		// given
		given(stationRepository.findAllByOrderByStationIdAsc()).willReturn(List.of(
				station(1, "서울"),
				station(4, "부산")));

		// when
		List<StationResponse> result = stationService.getStations();

		// then
		assertThat(result).containsExactly(
				new StationResponse(1, "서울"),
				new StationResponse(4, "부산"));
	}

	@Test
	@DisplayName("역이 하나도 없으면 빈 목록")
	void getStationsEmpty() {
		given(stationRepository.findAllByOrderByStationIdAsc()).willReturn(List.of());

		assertThat(stationService.getStations()).isEmpty();
	}

	/** Station 은 DB에서 읽어올 때만 만들어지므로, 테스트에서는 필드를 직접 채운다 */
	private Station station(int stationId, String stationName) {
		Station station = new Station();
		ReflectionTestUtils.setField(station, "stationId", stationId);
		ReflectionTestUtils.setField(station, "stationName", stationName);
		ReflectionTestUtils.setField(station, "city", "테스트시");
		return station;
	}
}
