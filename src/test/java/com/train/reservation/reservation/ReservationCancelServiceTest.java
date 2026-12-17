package com.train.reservation.reservation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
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
import com.train.reservation.payment.Payment;
import com.train.reservation.payment.PaymentRepository;
import com.train.reservation.payment.Refund;
import com.train.reservation.payment.RefundRepository;
import com.train.reservation.reservation.dto.CancelRequest;
import com.train.reservation.reservation.dto.CancelResponse;

/**
 * ReservationCancelService 테스트 (DB 사용 안 함)
 * 기본 상황: 회원 1의 예약 5001, 승객 2명 예약상세 7001, 7002, 결제 3001 (143500원)
 */
@ExtendWith(MockitoExtension.class)
class ReservationCancelServiceTest {

	@Mock ReservationRepository reservationRepository;
	@Mock ReservationDetailRepository reservationDetailRepository;
	@Mock TicketRepository ticketRepository;
	@Mock PaymentRepository paymentRepository;
	@Mock RefundRepository refundRepository;

	@InjectMocks
	ReservationCancelService reservationCancelService;

	@Test
	@DisplayName("결제 전(예약대기) 취소: 환불 0원, 예약·예약상세만 예약취소, 결제·승차권은 건드리지 않는다")
	void cancelBeforePayment() {
		Reservation reservation = reservation(1, "예약대기");
		List<ReservationDetail> details = details();
		givenReservation(reservation, LocalDateTime.now().plusDays(30), details);

		CancelResponse response = reservationCancelService.cancel(5001, new CancelRequest(1));

		assertThat(response.reservationStatus()).isEqualTo("예약취소");
		assertThat(response.refundAmount()).isEqualByComparingTo("0");
		assertThat(reservation.getReservationStatus()).isEqualTo("예약취소");
		assertThat(details).extracting(ReservationDetail::getDetailStatus).containsOnly("예약취소");
		verify(reservationRepository).save(reservation);
		verify(reservationDetailRepository).saveAll(details);
		verifyNoInteractions(paymentRepository, refundRepository, ticketRepository);
	}

	@Test
	@DisplayName("결제 후, 출발 8일 전 취소: 전액 환불, 결제는 환불, 승차권은 취소, 환불 기록 저장")
	void cancelAfterPaymentFullRefund() {
		Reservation reservation = reservation(1, "예약확정");
		List<ReservationDetail> details = details();
		givenReservation(reservation, LocalDateTime.now().plusDays(8), details);
		Payment payment = payment();
		given(paymentRepository.findFirstByReservationIdOrderByPaymentIdDesc(5001)).willReturn(Optional.of(payment));
		List<Ticket> tickets = List.of(ticket(7001), ticket(7002));
		given(ticketRepository.findByReservationDetailIdIn(List.of(7001, 7002))).willReturn(tickets);

		CancelResponse response = reservationCancelService.cancel(5001, new CancelRequest(1));

		// 응답
		assertThat(response.reservationStatus()).isEqualTo("예약취소");
		assertThat(response.refundAmount()).isEqualByComparingTo("143500");
		assertThat(response.refundAmount().scale()).isZero();

		// 환불 기록
		ArgumentCaptor<Refund> refund = ArgumentCaptor.forClass(Refund.class);
		verify(refundRepository).save(refund.capture());
		assertThat(refund.getValue().getPaymentId()).isEqualTo(3001);
		assertThat(refund.getValue().getRefundAmount()).isEqualByComparingTo("143500");
		assertThat(refund.getValue().getRefundStatus()).isEqualTo("COMPLETED");
		assertThat(refund.getValue().getRequestedAt()).isNotNull();
		assertThat(refund.getValue().getRefundedAt()).isNotNull();

		// 상태 변경
		verify(paymentRepository).save(payment);
		assertThat(payment.getPaymentStatus()).isEqualTo("환불");
		verify(ticketRepository).saveAll(tickets);
		assertThat(tickets).extracting(Ticket::getTicketStatus).containsOnly("취소");
		assertThat(reservation.getReservationStatus()).isEqualTo("예약취소");
		assertThat(details).extracting(ReservationDetail::getDetailStatus).containsOnly("예약취소");
	}

	@Test
	@DisplayName("결제 후, 출발 1일 전 취소: 취소는 되고 환불은 0원 (환불 기록은 0원으로 남긴다)")
	void cancelAfterPaymentNoRefund() {
		givenReservation(reservation(1, "예약확정"), LocalDateTime.now().plusDays(1), details());
		given(paymentRepository.findFirstByReservationIdOrderByPaymentIdDesc(5001)).willReturn(Optional.of(payment()));
		given(ticketRepository.findByReservationDetailIdIn(List.of(7001, 7002))).willReturn(List.of());

		CancelResponse response = reservationCancelService.cancel(5001, new CancelRequest(1));

		assertThat(response.refundAmount()).isEqualByComparingTo("0");
		ArgumentCaptor<Refund> refund = ArgumentCaptor.forClass(Refund.class);
		verify(refundRepository).save(refund.capture());
		assertThat(refund.getValue().getRefundAmount()).isEqualByComparingTo("0");
	}

	@Test
	@DisplayName("없는 예약이거나 다른 회원의 예약이면 404 RESERVATION_NOT_FOUND")
	void notFound() {
		given(reservationRepository.findByIdForUpdate(999)).willReturn(Optional.empty());
		given(reservationRepository.findByIdForUpdate(5001)).willReturn(Optional.of(reservation(1, "예약대기")));

		assertError(999, 1, ErrorCode.RESERVATION_NOT_FOUND);
		assertError(5001, 2, ErrorCode.RESERVATION_NOT_FOUND); // 다른 회원
		assertNothingSaved();
	}

	@Test
	@DisplayName("이미 취소한 예약이면 409 ALREADY_CANCELLED")
	void alreadyCancelled() {
		given(reservationRepository.findByIdForUpdate(5001)).willReturn(Optional.of(reservation(1, "예약취소")));

		assertError(5001, 1, ErrorCode.ALREADY_CANCELLED);
		assertNothingSaved();
	}

	@Test
	@DisplayName("열차가 이미 출발했으면 409 ALREADY_DEPARTED")
	void alreadyDeparted() {
		given(reservationRepository.findByIdForUpdate(5001)).willReturn(Optional.of(reservation(1, "예약확정")));
		given(reservationRepository.findDepartureAt(5001)).willReturn(LocalDateTime.now().minusMinutes(1));

		assertError(5001, 1, ErrorCode.ALREADY_DEPARTED);
		assertNothingSaved();
	}

	@Test
	@DisplayName("자동 취소: 마감 지난 예약대기만 예약취소로 바꾸고, 그 사이 결제된 예약은 건드리지 않는다")
	void cancelExpired() {
		Reservation pending = reservation(1, "예약대기");
		Reservation paidMeanwhile = reservation(1, "예약확정");
		given(reservationRepository.findExpiredPendingIds(any(LocalDateTime.class))).willReturn(List.of(5001, 5002));
		given(reservationRepository.findByIdForUpdate(5001)).willReturn(Optional.of(pending));
		given(reservationRepository.findByIdForUpdate(5002)).willReturn(Optional.of(paidMeanwhile));
		List<ReservationDetail> details = details();
		given(reservationDetailRepository.findByReservationIdOrderByReservationDetailIdAsc(5001)).willReturn(details);

		int count = reservationCancelService.cancelExpired();

		assertThat(count).isEqualTo(1);
		assertThat(pending.getReservationStatus()).isEqualTo("예약취소");
		assertThat(details).extracting(ReservationDetail::getDetailStatus).containsOnly("예약취소");
		assertThat(paidMeanwhile.getReservationStatus()).isEqualTo("예약확정");
		verify(reservationRepository).save(pending);
		verify(reservationRepository, never()).save(paidMeanwhile);
	}

	@Test
	@DisplayName("자동 취소: 대상이 없으면 0건")
	void cancelExpiredNothing() {
		given(reservationRepository.findExpiredPendingIds(any(LocalDateTime.class))).willReturn(List.of());

		assertThat(reservationCancelService.cancelExpired()).isZero();
		verify(reservationRepository, never()).save(any());
	}

	// ===== 도우미 =====

	private void givenReservation(Reservation reservation, LocalDateTime departureAt, List<ReservationDetail> details) {
		given(reservationRepository.findByIdForUpdate(5001)).willReturn(Optional.of(reservation));
		given(reservationRepository.findDepartureAt(5001)).willReturn(departureAt);
		given(reservationDetailRepository.findByReservationIdOrderByReservationDetailIdAsc(5001)).willReturn(details);
	}

	private void assertError(int reservationId, int memberId, ErrorCode errorCode) {
		assertThatThrownBy(() -> reservationCancelService.cancel(reservationId, new CancelRequest(memberId)))
				.isInstanceOf(BusinessException.class)
				.extracting("errorCode")
				.isEqualTo(errorCode);
	}

	private void assertNothingSaved() {
		verify(reservationRepository, never()).save(any());
		verifyNoInteractions(reservationDetailRepository, paymentRepository, refundRepository, ticketRepository);
	}

	/** 엔티티 생성자가 protected 라서 BeanUtils 로 만들고 필드를 직접 채운다 */
	private Reservation reservation(int memberId, String status) {
		Reservation reservation = BeanUtils.instantiateClass(Reservation.class);
		ReflectionTestUtils.setField(reservation, "reservationId", 5001);
		ReflectionTestUtils.setField(reservation, "memberId", memberId);
		ReflectionTestUtils.setField(reservation, "reservationStatus", status);
		return reservation;
	}

	private List<ReservationDetail> details() {
		return List.of(detail(7001), detail(7002));
	}

	private ReservationDetail detail(int detailId) {
		ReservationDetail detail = BeanUtils.instantiateClass(ReservationDetail.class);
		ReflectionTestUtils.setField(detail, "reservationDetailId", detailId);
		ReflectionTestUtils.setField(detail, "reservationId", 5001);
		ReflectionTestUtils.setField(detail, "detailStatus", "예약확정");
		return detail;
	}

	private Payment payment() {
		Payment payment = BeanUtils.instantiateClass(Payment.class);
		ReflectionTestUtils.setField(payment, "paymentId", 3001);
		ReflectionTestUtils.setField(payment, "reservationId", 5001);
		ReflectionTestUtils.setField(payment, "paymentAmount", new BigDecimal("143500.00"));
		ReflectionTestUtils.setField(payment, "paymentStatus", "결제완료");
		return payment;
	}

	private Ticket ticket(int detailId) {
		Ticket ticket = BeanUtils.instantiateClass(Ticket.class);
		ReflectionTestUtils.setField(ticket, "reservationDetailId", detailId);
		ReflectionTestUtils.setField(ticket, "ticketStatus", "발권");
		return ticket;
	}
}
