package com.train.reservation.train;

import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.train.reservation.global.exception.BusinessException;
import com.train.reservation.global.exception.ErrorCode;
import com.train.reservation.train.dto.SeatResponse;

/**
 * SeatController 테스트 (DB 사용 안 함, 서버도 띄우지 않음)
 */
@WebMvcTest(SeatController.class)
class SeatControllerTest {

	@Autowired
	MockMvc mockMvc;

	@MockitoBean
	SeatService seatService;

	@Test
	@DisplayName("좌석 조회 성공: 200, 명세의 필드 이름 그대로 나간다")
	void getSeats() throws Exception {
		given(seatService.getSeats(101, null, null)).willReturn(List.of(
				new SeatResponse(110, 2, "1A", "일반실", "AVAILABLE", false),
				new SeatResponse(111, 2, "1B", "일반실", "AVAILABLE", true),
				new SeatResponse(112, 2, "1C", "일반실", "BROKEN", false)));

		mockMvc.perform(get("/api/train-runs/101/seats"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.length()").value(3))
				.andExpect(jsonPath("$[0].seatId").value(110))
				.andExpect(jsonPath("$[0].carNo").value(2))
				.andExpect(jsonPath("$[0].seatNo").value("1A"))
				.andExpect(jsonPath("$[0].seatClass").value("일반실"))
				.andExpect(jsonPath("$[0].seatStatus").value("AVAILABLE"))
				.andExpect(jsonPath("$[0].reserved").value(false))
				.andExpect(jsonPath("$[1].seatId").value(111))
				.andExpect(jsonPath("$[1].reserved").value(true))
				.andExpect(jsonPath("$[2].seatStatus").value("BROKEN"))
				.andExpect(jsonPath("$[2].reserved").value(false));
	}

	@Test
	@DisplayName("없는 운행이면 404 TRAIN_RUN_NOT_FOUND")
	void trainRunNotFound() throws Exception {
		given(seatService.getSeats(999, null, null)).willThrow(new BusinessException(ErrorCode.TRAIN_RUN_NOT_FOUND));

		mockMvc.perform(get("/api/train-runs/999/seats"))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("TRAIN_RUN_NOT_FOUND"));
	}

	@Test
	@DisplayName("구간(출발역, 도착역)을 쿼리 파라미터로 받아 서비스에 넘긴다")
	void getSeatsWithSection() throws Exception {
		given(seatService.getSeats(101, 2, 4)).willReturn(List.of(
				new SeatResponse(110, 2, "1A", "일반실", "AVAILABLE", false)));

		mockMvc.perform(get("/api/train-runs/101/seats").param("departureStationId", "2").param("arrivalStationId", "4"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[0].reserved").value(false));
	}

	@Test
	@DisplayName("운행 ID가 숫자가 아니면 400 INVALID_INPUT")
	void wrongTrainRunId() throws Exception {
		mockMvc.perform(get("/api/train-runs/abc/seats"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("INVALID_INPUT"));

		verifyNoInteractions(seatService);
	}
}
