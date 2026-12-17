package com.train.reservation.payment;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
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
import org.springframework.test.web.servlet.ResultActions;

import com.train.reservation.global.exception.BusinessException;
import com.train.reservation.global.exception.ErrorCode;
import com.train.reservation.payment.dto.PaymentRequest;
import com.train.reservation.payment.dto.PaymentResponse;

/**
 * PaymentController 테스트 (DB 사용 안 함, 서버도 띄우지 않음)
 */
@WebMvcTest(PaymentController.class)
class PaymentControllerTest {

	@Autowired
	MockMvc mockMvc;

	@MockitoBean
	PaymentService paymentService;

	@Test
	@DisplayName("결제 성공: 201, 명세의 필드 이름 그대로 나간다")
	void pay() throws Exception {
		given(paymentService.pay(eq(5001), any(PaymentRequest.class)))
				.willReturn(new PaymentResponse(3001, new BigDecimal("119600"), "결제완료", "예약확정"));

		pay(5001, """
				{ "memberId": 1, "paymentMethod": "카드" }
				""")
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.paymentId").value(3001))
				.andExpect(jsonPath("$.paymentAmount").value(119600))
				.andExpect(jsonPath("$.paymentStatus").value("결제완료"))
				.andExpect(jsonPath("$.reservationStatus").value("예약확정"));
	}

	@Test
	@DisplayName("결제수단이 카드/계좌이체가 아니면 400 INVALID_INPUT, Service는 부르지 않는다")
	void wrongPaymentMethod() throws Exception {
		pay(5001, """
				{ "memberId": 1, "paymentMethod": "현금" }
				""")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("INVALID_INPUT"));

		verifyNoInteractions(paymentService);
	}

	@Test
	@DisplayName("memberId 가 없으면 400 INVALID_INPUT")
	void noMemberId() throws Exception {
		pay(5001, """
				{ "paymentMethod": "카드" }
				""")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("INVALID_INPUT"));

		verifyNoInteractions(paymentService);
	}

	@Test
	@DisplayName("없는 예약이거나 다른 회원의 예약이면 404 RESERVATION_NOT_FOUND")
	void reservationNotFound() throws Exception {
		given(paymentService.pay(eq(5001), any(PaymentRequest.class)))
				.willThrow(new BusinessException(ErrorCode.RESERVATION_NOT_FOUND));

		pay(5001, """
				{ "memberId": 2, "paymentMethod": "카드" }
				""")
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("RESERVATION_NOT_FOUND"));
	}

	@Test
	@DisplayName("이미 결제한 예약이면 409 ALREADY_PAID")
	void alreadyPaid() throws Exception {
		given(paymentService.pay(eq(5001), any(PaymentRequest.class)))
				.willThrow(new BusinessException(ErrorCode.ALREADY_PAID));

		pay(5001, """
				{ "memberId": 1, "paymentMethod": "카드" }
				""")
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("ALREADY_PAID"));
	}

	@Test
	@DisplayName("취소된 예약이면 409 RESERVATION_CANCELLED")
	void cancelled() throws Exception {
		given(paymentService.pay(eq(5001), any(PaymentRequest.class)))
				.willThrow(new BusinessException(ErrorCode.RESERVATION_CANCELLED));

		pay(5001, """
				{ "memberId": 1, "paymentMethod": "카드" }
				""")
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("RESERVATION_CANCELLED"));
	}

	@Test
	@DisplayName("출발 10분 전이 지났으면 409 RESERVATION_CLOSED")
	void closed() throws Exception {
		given(paymentService.pay(eq(5001), any(PaymentRequest.class)))
				.willThrow(new BusinessException(ErrorCode.RESERVATION_CLOSED));

		pay(5001, """
				{ "memberId": 1, "paymentMethod": "카드" }
				""")
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("RESERVATION_CLOSED"));
	}

	private ResultActions pay(int reservationId, String body) throws Exception {
		return mockMvc.perform(post("/api/reservations/" + reservationId + "/payment")
				.contentType(MediaType.APPLICATION_JSON)
				.content(body));
	}
}
