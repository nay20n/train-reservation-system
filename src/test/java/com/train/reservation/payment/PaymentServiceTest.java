package com.train.reservation.payment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.BeanUtils;
import org.springframework.test.util.ReflectionTestUtils;

import com.train.reservation.global.exception.BusinessException;
import com.train.reservation.global.exception.ErrorCode;
import com.train.reservation.payment.dto.PaymentRequest;
import com.train.reservation.payment.dto.PaymentResponse;
import com.train.reservation.reservation.Reservation;
import com.train.reservation.reservation.ReservationDetail;
import com.train.reservation.reservation.ReservationDetailRepository;
import com.train.reservation.reservation.ReservationRepository;
import com.train.reservation.reservation.Ticket;
import com.train.reservation.reservation.TicketRepository;

/**
 * PaymentService 테스트 (DB 사용 안 함)
 * 기본 상황: 회원 1의 예약 5001 (예약대기), 승객 2명 예약상세 7001(59800), 7002(83700)
 */
@ExtendWith(MockitoExtension.class)
class PaymentServiceTest {

	@Mock ReservationRepository reservationRepository;
	@Mock ReservationDetailRepository reservationDetailRepository;
	@Mock PaymentRepository paymentRepository;
	@Mock TicketRepository ticketRepository;

	@InjectMocks
	PaymentService paymentService;

	@Test
	@DisplayName("결제 성공: 금액은 예약상세 금액의 합, 예약·예약상세는 예약확정, 승객마다 승차권 발권")
	void pay() {
		// given
		Reservation reservation = reservation(1, "예약대기");
		List<ReservationDetail> details = List.of(detail(7001, "59800.00"), detail(7002, "83700.00"));
		given(reservationRepository.findByIdForUpdate(5001)).willReturn(Optional.of(reservation));
		given(reservationRepository.findDepartureAt(5001)).willReturn(LocalDateTime.now().plusDays(30));
		given(reservationDetailRepository.findByReservationIdOrderByReservationDetailIdAsc(5001)).willReturn(details);
		given(paymentRepository.save(any(Payment.class))).willAnswer(invocation -> {
			Payment payment = invocation.getArgument(0);
			ReflectionTestUtils.setField(payment, "paymentId", 3001);
			return payment;
		});

		// when
		PaymentResponse response = paymentService.pay(5001, new PaymentRequest(1, "카드"));

		// then: 응답
		assertThat(response.paymentId()).isEqualTo(3001);
		assertThat(response.paymentAmount()).isEqualByComparingTo("143500"); // 59800 + 83700
		assertThat(response.paymentAmount().scale()).isZero();
		assertThat(response.paymentStatus()).isEqualTo("결제완료");
		assertThat(response.reservationStatus()).isEqualTo("예약확정");

		// then: 결제 저장
		ArgumentCaptor<Payment> payment = ArgumentCaptor.forClass(Payment.class);
		verify(paymentRepository).save(payment.capture());
		assertThat(payment.getValue().getReservationId()).isEqualTo(5001);
		assertThat(payment.getValue().getPaymentMethod()).isEqualTo("카드");
		assertThat(payment.getValue().getPaidAt()).isNotNull();

		// then: 예약, 예약상세 상태 변경
		verify(reservationRepository).save(reservation);
		assertThat(reservation.getReservationStatus()).isEqualTo("예약확정");
		verify(reservationDetailRepository).saveAll(details);
		assertThat(details).extracting(ReservationDetail::getDetailStatus).containsOnly("예약확정");

		// then: 승차권 2장
		@SuppressWarnings("unchecked")
		ArgumentCaptor<List<Ticket>> tickets = ArgumentCaptor.forClass(List.class);
		verify(ticketRepository).saveAll(tickets.capture());
		assertThat(tickets.getValue()).extracting(Ticket::getReservationDetailId).containsExactly(7001, 7002);
		assertThat(tickets.getValue()).extracting(Ticket::getTicketStatus).containsOnly("발권");
		assertThat(tickets.getValue()).extracting(Ticket::getIssuedAt).doesNotContainNull();
	}

	@Test
	@DisplayName("없는 예약이면 404 RESERVATION_NOT_FOUND, 아무것도 저장하지 않는다")
	void reservationNotFound() {
		given(reservationRepository.findByIdForUpdate(999)).willReturn(Optional.empty());

		assertError(999, new PaymentRequest(1, "카드"), ErrorCode.RESERVATION_NOT_FOUND);
		assertNothingSaved();
	}

	@Test
	@DisplayName("다른 회원의 예약이면 404 RESERVATION_NOT_FOUND (예약이 있다는 것도 알려주지 않음)")
	void otherMembersReservation() {
		given(reservationRepository.findByIdForUpdate(5001)).willReturn(Optional.of(reservation(1, "예약대기")));

		assertError(5001, new PaymentRequest(2, "카드"), ErrorCode.RESERVATION_NOT_FOUND);
		assertNothingSaved();
	}

	@Test
	@DisplayName("취소된 예약이면 409 RESERVATION_CANCELLED")
	void cancelledReservation() {
		given(reservationRepository.findByIdForUpdate(5001)).willReturn(Optional.of(reservation(1, "예약취소")));

		assertError(5001, new PaymentRequest(1, "카드"), ErrorCode.RESERVATION_CANCELLED);
		assertNothingSaved();
	}

	@Test
	@DisplayName("이미 결제한 예약(예약확정)이면 409 ALREADY_PAID")
	void alreadyPaid() {
		given(reservationRepository.findByIdForUpdate(5001)).willReturn(Optional.of(reservation(1, "예약확정")));

		assertError(5001, new PaymentRequest(1, "계좌이체"), ErrorCode.ALREADY_PAID);
		assertNothingSaved();
	}

	@Test
	@DisplayName("출발 10분 전이 지났으면 409 RESERVATION_CLOSED, 아무것도 저장하지 않는다")
	void paymentClosed() {
		given(reservationRepository.findByIdForUpdate(5001)).willReturn(Optional.of(reservation(1, "예약대기")));
		given(reservationRepository.findDepartureAt(5001)).willReturn(LocalDateTime.now().plusMinutes(9));

		assertError(5001, new PaymentRequest(1, "카드"), ErrorCode.RESERVATION_CLOSED);
		assertNothingSaved();
	}

	private void assertError(int reservationId, PaymentRequest request, ErrorCode errorCode) {
		assertThatThrownBy(() -> paymentService.pay(reservationId, request))
				.isInstanceOf(BusinessException.class)
				.extracting("errorCode")
				.isEqualTo(errorCode);
	}

	private void assertNothingSaved() {
		verifyNoInteractions(reservationDetailRepository, paymentRepository, ticketRepository);
		verify(reservationRepository, never()).save(any());
		verify(ticketRepository, never()).saveAll(anyList());
	}

	/** 엔티티 생성자가 protected 라서 BeanUtils 로 만들고 필드를 직접 채운다 */
	private Reservation reservation(int memberId, String status) {
		Reservation reservation = BeanUtils.instantiateClass(Reservation.class);
		ReflectionTestUtils.setField(reservation, "reservationId", 5001);
		ReflectionTestUtils.setField(reservation, "memberId", memberId);
		ReflectionTestUtils.setField(reservation, "reservationStatus", status);
		return reservation;
	}

	private ReservationDetail detail(int detailId, String fareAmount) {
		ReservationDetail detail = BeanUtils.instantiateClass(ReservationDetail.class);
		ReflectionTestUtils.setField(detail, "reservationDetailId", detailId);
		ReflectionTestUtils.setField(detail, "reservationId", 5001);
		ReflectionTestUtils.setField(detail, "fareAmount", new BigDecimal(fareAmount));
		ReflectionTestUtils.setField(detail, "detailStatus", "예약대기");
		return detail;
	}
}
