package com.train.reservation.reservation;

import static org.hamcrest.Matchers.nullValue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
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
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import com.train.reservation.global.exception.BusinessException;
import com.train.reservation.global.exception.ErrorCode;
import com.train.reservation.reservation.dto.CancelRequest;
import com.train.reservation.reservation.dto.CancelResponse;
import com.train.reservation.reservation.dto.PassengerDetailResponse;
import com.train.reservation.reservation.dto.PaymentInfoResponse;
import com.train.reservation.reservation.dto.ReservationDetailResponse;
import com.train.reservation.reservation.dto.ReservationRequest;
import com.train.reservation.reservation.dto.ReservationResponse;
import com.train.reservation.reservation.dto.ReservationSummaryResponse;

/**
 * ReservationController 테스트 (DB 사용 안 함, 서버도 띄우지 않음)
 */
@WebMvcTest(ReservationController.class)
class ReservationControllerTest {

	@Autowired
	MockMvc mockMvc;

	@MockitoBean
	ReservationService reservationService;

	@MockitoBean
	ReservationCancelService reservationCancelService;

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
	@DisplayName("내 예약 목록: 200, 명세의 필드 이름과 형식(날짜 2026-12-01, 시간 06:00) 그대로 나간다")
	void getMyReservations() throws Exception {
		given(reservationService.getMyReservations(1)).willReturn(List.of(
				new ReservationSummaryResponse(5001, "R20261201-0001", "예약확정", "KTX 001", LocalDate.of(2026, 12, 1),
						"서울", LocalTime.of(6, 0), "부산", LocalTime.of(8, 40), 2, new BigDecimal("119600"))));

		mockMvc.perform(get("/api/reservations").param("memberId", "1"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.length()").value(1))
				.andExpect(jsonPath("$[0].reservationId").value(5001))
				.andExpect(jsonPath("$[0].reservationCode").value("R20261201-0001"))
				.andExpect(jsonPath("$[0].reservationStatus").value("예약확정"))
				.andExpect(jsonPath("$[0].trainNo").value("KTX 001"))
				.andExpect(jsonPath("$[0].runDate").value("2026-12-01"))
				.andExpect(jsonPath("$[0].departureStationName").value("서울"))
				.andExpect(jsonPath("$[0].departureTime").value("06:00"))
				.andExpect(jsonPath("$[0].arrivalStationName").value("부산"))
				.andExpect(jsonPath("$[0].arrivalTime").value("08:40"))
				.andExpect(jsonPath("$[0].passengerCount").value(2))
				.andExpect(jsonPath("$[0].totalAmount").value(119600));
	}

	@Test
	@DisplayName("내 예약이 없으면 200 빈 배열 []")
	void noReservations() throws Exception {
		given(reservationService.getMyReservations(1)).willReturn(List.of());

		mockMvc.perform(get("/api/reservations").param("memberId", "1"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.length()").value(0));
	}

	@Test
	@DisplayName("memberId 가 없거나 숫자가 아니면 400 INVALID_INPUT")
	void wrongMemberId() throws Exception {
		mockMvc.perform(get("/api/reservations"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("INVALID_INPUT"));
		mockMvc.perform(get("/api/reservations").param("memberId", "abc"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("INVALID_INPUT"));

		verifyNoInteractions(reservationService);
	}

	@Test
	@DisplayName("예약 상세: 200, 명세의 필드 이름·형식 그대로 (승객 목록, 결제 정보 포함)")
	void getReservation() throws Exception {
		given(reservationService.getReservation(5001, 1)).willReturn(detail("예약확정",
				List.of(new PassengerDetailResponse("홍길동", 3, "1A", "일반실", new BigDecimal("59800"), "발권"),
						new PassengerDetailResponse("김철수", 3, "1C", "일반실", new BigDecimal("59800"), "발권")),
				new PaymentInfoResponse("카드", new BigDecimal("119600"), "결제완료", null, null)));

		mockMvc.perform(get("/api/reservations/5001").param("memberId", "1"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.reservationId").value(5001))
				.andExpect(jsonPath("$.reservationCode").value("R20261201-0001"))
				.andExpect(jsonPath("$.reservationStatus").value("예약확정"))
				.andExpect(jsonPath("$.trainNo").value("KTX 001"))
				.andExpect(jsonPath("$.runDate").value("2026-12-01"))
				.andExpect(jsonPath("$.departureStationName").value("서울"))
				.andExpect(jsonPath("$.departureTime").value("06:00"))
				.andExpect(jsonPath("$.arrivalStationName").value("부산"))
				.andExpect(jsonPath("$.arrivalTime").value("08:40"))
				.andExpect(jsonPath("$.passengers.length()").value(2))
				.andExpect(jsonPath("$.passengers[0].passengerName").value("홍길동"))
				.andExpect(jsonPath("$.passengers[0].carNo").value(3))
				.andExpect(jsonPath("$.passengers[0].seatNo").value("1A"))
				.andExpect(jsonPath("$.passengers[0].seatClass").value("일반실"))
				.andExpect(jsonPath("$.passengers[0].fareAmount").value(59800))
				.andExpect(jsonPath("$.passengers[0].ticketStatus").value("발권"))
				.andExpect(jsonPath("$.payment.paymentMethod").value("카드"))
				.andExpect(jsonPath("$.payment.paymentAmount").value(119600))
				.andExpect(jsonPath("$.payment.paymentStatus").value("결제완료"));
	}

	@Test
	@DisplayName("예약 상세(결제 전): payment 와 ticketStatus 가 null 로 나간다")
	void getReservationNotPaid() throws Exception {
		given(reservationService.getReservation(5001, 1)).willReturn(detail("예약대기",
				List.of(new PassengerDetailResponse("홍길동", 3, "1A", "일반실", new BigDecimal("59800"), null)),
				null));

		mockMvc.perform(get("/api/reservations/5001").param("memberId", "1"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.reservationStatus").value("예약대기"))
				.andExpect(jsonPath("$.passengers[0].ticketStatus").value(nullValue()))
				.andExpect(jsonPath("$.payment").value(nullValue()));
	}

	@Test
	@DisplayName("없는 예약이거나 다른 회원의 예약이면 404 RESERVATION_NOT_FOUND")
	void reservationNotFound() throws Exception {
		given(reservationService.getReservation(5001, 2)).willThrow(new BusinessException(ErrorCode.RESERVATION_NOT_FOUND));

		mockMvc.perform(get("/api/reservations/5001").param("memberId", "2"))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("RESERVATION_NOT_FOUND"));
	}

	@Test
	@DisplayName("예약 ID가 숫자가 아니거나 memberId 가 없으면 400 INVALID_INPUT")
	void wrongReservationId() throws Exception {
		mockMvc.perform(get("/api/reservations/abc").param("memberId", "1"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("INVALID_INPUT"));
		mockMvc.perform(get("/api/reservations/5001"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("INVALID_INPUT"));

		verifyNoInteractions(reservationService);
	}

	/** 예약 5001: KTX 001 2026-12-01 서울 06:00 → 부산 08:40 */
	private ReservationDetailResponse detail(String status, List<PassengerDetailResponse> passengers,
			PaymentInfoResponse payment) {
		return new ReservationDetailResponse(5001, "R20261201-0001", status, "KTX 001", LocalDate.of(2026, 12, 1),
				"서울", LocalTime.of(6, 0), "부산", LocalTime.of(8, 40), passengers, payment);
	}

	@Test
	@DisplayName("예약 취소: 200, 예약취소 상태와 환불 금액")
	void cancel() throws Exception {
		given(reservationCancelService.cancel(eq(5001), any(CancelRequest.class)))
				.willReturn(new CancelResponse("예약취소", new BigDecimal("59800")));

		cancel(5001, "{ \"memberId\": 1 }")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.reservationStatus").value("예약취소"))
				.andExpect(jsonPath("$.refundAmount").value(59800));
	}

	@Test
	@DisplayName("예약 취소에 memberId 가 없으면 400 INVALID_INPUT")
	void cancelWithoutMemberId() throws Exception {
		cancel(5001, "{}")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("INVALID_INPUT"));

		verifyNoInteractions(reservationCancelService);
	}

	@Test
	@DisplayName("예약 취소 실패: 404 RESERVATION_NOT_FOUND, 409 ALREADY_CANCELLED, 409 ALREADY_DEPARTED")
	void cancelErrors() throws Exception {
		given(reservationCancelService.cancel(eq(1), any(CancelRequest.class)))
				.willThrow(new BusinessException(ErrorCode.RESERVATION_NOT_FOUND));
		given(reservationCancelService.cancel(eq(2), any(CancelRequest.class)))
				.willThrow(new BusinessException(ErrorCode.ALREADY_CANCELLED));
		given(reservationCancelService.cancel(eq(3), any(CancelRequest.class)))
				.willThrow(new BusinessException(ErrorCode.ALREADY_DEPARTED));

		cancel(1, "{ \"memberId\": 1 }").andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("RESERVATION_NOT_FOUND"));
		cancel(2, "{ \"memberId\": 1 }").andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("ALREADY_CANCELLED"));
		cancel(3, "{ \"memberId\": 1 }").andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("ALREADY_DEPARTED"));
	}

	private ResultActions cancel(int reservationId, String body) throws Exception {
		return mockMvc.perform(post("/api/reservations/" + reservationId + "/cancel")
				.contentType(MediaType.APPLICATION_JSON).content(body));
	}

	@Test
	@DisplayName("예약하기: 출발 10분 전이 지났으면 409 RESERVATION_CLOSED")
	void reservationClosed() throws Exception {
		given(reservationService.reserve(any(ReservationRequest.class)))
				.willThrow(new BusinessException(ErrorCode.RESERVATION_CLOSED));

		mockMvc.perform(post("/api/reservations").contentType(MediaType.APPLICATION_JSON).content(REQUEST))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("RESERVATION_CLOSED"));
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
