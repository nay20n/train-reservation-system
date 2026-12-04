package com.train.reservation.train;

import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.train.reservation.global.exception.BusinessException;
import com.train.reservation.global.exception.ErrorCode;
import com.train.reservation.train.dto.FareResponse;
import com.train.reservation.train.dto.TrainRunResponse;

/**
 * TrainRunController 테스트 (DB 사용 안 함, 서버도 띄우지 않음)
 *
 * - @WebMvcTest  : Controller 와 GlobalExceptionHandler 만 띄워서 가짜 HTTP 요청(MockMvc)을 보낸다.
 * - @MockitoBean : Service 는 가짜로 바꾼다. → 요청 파라미터, JSON 응답 형식, 에러 응답만 확인하는 테스트
 */
@WebMvcTest(TrainRunController.class)
class TrainRunControllerTest {

	@Autowired
	MockMvc mockMvc;

	@MockitoBean
	TrainRunService trainRunService;

	static final LocalDate DATE = LocalDate.of(2026, 12, 1);

	@Test
	@DisplayName("열차 조회 성공: 200, 시간은 HH:mm, 금액은 소수점 없이 나간다")
	void searchSuccess() throws Exception {
		given(trainRunService.searchTrainRuns(1, 4, DATE)).willReturn(List.of(
				new TrainRunResponse(101, "KTX 001", "KTX", LocalTime.of(6, 0), LocalTime.of(8, 40), List.of(
						new FareResponse("일반실", new BigDecimal("59800")),
						new FareResponse("특실", new BigDecimal("83700"))))));

		mockMvc.perform(get("/api/train-runs")
						.param("departureStationId", "1")
						.param("arrivalStationId", "4")
						.param("date", "2026-12-01"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.length()").value(1))
				.andExpect(jsonPath("$[0].trainRunId").value(101))
				.andExpect(jsonPath("$[0].trainNo").value("KTX 001"))
				.andExpect(jsonPath("$[0].trainType").value("KTX"))
				.andExpect(jsonPath("$[0].departureTime").value("06:00"))
				.andExpect(jsonPath("$[0].arrivalTime").value("08:40"))
				.andExpect(jsonPath("$[0].fares[0].seatClass").value("일반실"))
				.andExpect(jsonPath("$[0].fares[0].fareAmount").value(59800))
				.andExpect(jsonPath("$[0].fares[1].seatClass").value("특실"))
				.andExpect(jsonPath("$[0].fares[1].fareAmount").value(83700));
	}

	@Test
	@DisplayName("결과가 없으면 200 + 빈 배열")
	void searchEmpty() throws Exception {
		given(trainRunService.searchTrainRuns(1, 4, DATE)).willReturn(List.of());

		mockMvc.perform(get("/api/train-runs")
						.param("departureStationId", "1")
						.param("arrivalStationId", "4")
						.param("date", "2026-12-01"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.length()").value(0));
	}

	@Test
	@DisplayName("출발역과 도착역이 같으면 400 SAME_STATION")
	void sameStation() throws Exception {
		given(trainRunService.searchTrainRuns(1, 1, DATE)).willThrow(new BusinessException(ErrorCode.SAME_STATION));

		mockMvc.perform(get("/api/train-runs")
						.param("departureStationId", "1")
						.param("arrivalStationId", "1")
						.param("date", "2026-12-01"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("SAME_STATION"));
	}

	@Test
	@DisplayName("date 파라미터가 빠지면 400 INVALID_INPUT")
	void missingDate() throws Exception {
		mockMvc.perform(get("/api/train-runs")
						.param("departureStationId", "1")
						.param("arrivalStationId", "4"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("INVALID_INPUT"));

		verifyNoInteractions(trainRunService);
	}

	@Test
	@DisplayName("date 형식이 틀리면 400 INVALID_INPUT")
	void wrongDateFormat() throws Exception {
		mockMvc.perform(get("/api/train-runs")
						.param("departureStationId", "1")
						.param("arrivalStationId", "4")
						.param("date", "2026/12/01"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("INVALID_INPUT"));

		verifyNoInteractions(trainRunService);
	}

	@Test
	@DisplayName("역 ID가 숫자가 아니면 400 INVALID_INPUT")
	void wrongStationId() throws Exception {
		mockMvc.perform(get("/api/train-runs")
						.param("departureStationId", "서울")
						.param("arrivalStationId", "4")
						.param("date", "2026-12-01"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("INVALID_INPUT"));

		verifyNoInteractions(trainRunService);
	}
}
