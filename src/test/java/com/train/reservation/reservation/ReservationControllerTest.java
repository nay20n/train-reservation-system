package com.train.reservation.reservation;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.train.reservation.global.exception.BusinessException;
import com.train.reservation.global.exception.ErrorCode;
import com.train.reservation.reservation.dto.ReservationRequest;
import com.train.reservation.reservation.dto.ReservationResponse;

/**
 * ReservationController 테스트 (DB 사용 안 함, 서버도 띄우지 않음)
 */
@WebMvcTest(ReservationController.class)
class ReservationControllerTest {

	@Autowired
	MockMvc mockMvc;

	@MockitoBean
	ReservationService reservationService;

	/** 명세의 요청 예시 그대로 */
	static final String REQUEST = """
			{
			  "memberId": 1,
			  "trainRunId": 101,
			  "departureStationId": 1,
			  "arrivalStationId": 4,
			  "passengers": [
			    { "passengerName": "홍길동", "birthDate": "1995-03-10", "seatId": 301 },
			    { "passengerName": "김철수", "birthDate": "1996-07-21", "seatId": 303 }
			  ]
			}
			""";

	@Test
	@DisplayName("예약 성공: 201, 명세의 필드 이름 그대로 나간다")
	void reserve() throws Exception {
		given(reservationService.reserve(any(ReservationRequest.class))).willReturn(
				new ReservationResponse(5001, "R20261201-0001", "예약대기", new BigDecimal("119600")));

		mockMvc.perform(post("/api/reservations").contentType(MediaType.APPLICATION_JSON).content(REQUEST))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.reservationId").value(5001))
				.andExpect(jsonPath("$.reservationCode").value("R20261201-0001"))
				.andExpect(jsonPath("$.reservationStatus").value("예약대기"))
				.andExpect(jsonPath("$.totalAmount").value(119600));
	}

	@Test
	@DisplayName("승객이 없으면 400 INVALID_INPUT, Service는 부르지 않는다")
	void noPassenger() throws Exception {
		String request = """
				{ "memberId": 1, "trainRunId": 101, "departureStationId": 1, "arrivalStationId": 4, "passengers": [] }
				""";

		mockMvc.perform(post("/api/reservations").contentType(MediaType.APPLICATION_JSON).content(request))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("INVALID_INPUT"));

		verifyNoInteractions(reservationService);
	}

	@Test
	@DisplayName("승객 이름이나 좌석이 비어 있으면 400 INVALID_INPUT")
	void blankPassenger() throws Exception {
		String request = """
				{ "memberId": 1, "trainRunId": 101, "departureStationId": 1, "arrivalStationId": 4,
				  "passengers": [ { "passengerName": "", "birthDate": "1995-03-10", "seatId": null } ] }
				""";

		mockMvc.perform(post("/api/reservations").contentType(MediaType.APPLICATION_JSON).content(request))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("INVALID_INPUT"));

		verifyNoInteractions(reservationService);
	}

	@Test
	@DisplayName("운행 ID가 없으면 400 INVALID_INPUT")
	void noTrainRunId() throws Exception {
		String request = """
				{ "memberId": 1, "departureStationId": 1, "arrivalStationId": 4,
				  "passengers": [ { "passengerName": "홍길동", "seatId": 301 } ] }
				""";

		mockMvc.perform(post("/api/reservations").contentType(MediaType.APPLICATION_JSON).content(request))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("INVALID_INPUT"));
	}

	@Test
	@DisplayName("없는 운행이면 404 TRAIN_RUN_NOT_FOUND")
	void trainRunNotFound() throws Exception {
		given(reservationService.reserve(any(ReservationRequest.class)))
				.willThrow(new BusinessException(ErrorCode.TRAIN_RUN_NOT_FOUND));

		mockMvc.perform(post("/api/reservations").contentType(MediaType.APPLICATION_JSON).content(REQUEST))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("TRAIN_RUN_NOT_FOUND"));
	}

	@Test
	@DisplayName("이미 예약된 좌석이면 409 SEAT_ALREADY_RESERVED")
	void seatAlreadyReserved() throws Exception {
		given(reservationService.reserve(any(ReservationRequest.class)))
				.willThrow(new BusinessException(ErrorCode.SEAT_ALREADY_RESERVED));

		mockMvc.perform(post("/api/reservations").contentType(MediaType.APPLICATION_JSON).content(REQUEST))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("SEAT_ALREADY_RESERVED"))
				.andExpect(jsonPath("$.message").value("이미 예약된 좌석입니다."));
	}
}
