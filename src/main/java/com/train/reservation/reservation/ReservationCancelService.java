package com.train.reservation.reservation;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.train.reservation.global.exception.BusinessException;
import com.train.reservation.global.exception.ErrorCode;
import com.train.reservation.payment.Payment;
import com.train.reservation.payment.PaymentRepository;
import com.train.reservation.payment.Refund;
import com.train.reservation.payment.RefundRepository;
import com.train.reservation.reservation.dto.CancelRequest;
import com.train.reservation.reservation.dto.CancelResponse;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * 예약 취소 (API명세 10. 예약 취소)와 결제 마감이 지난 예약의 자동 취소
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ReservationCancelService {

	private final ReservationRepository reservationRepository;
	private final ReservationDetailRepository reservationDetailRepository;
	private final TicketRepository ticketRepository;
	private final PaymentRepository paymentRepository;
	private final RefundRepository refundRepository;

	/**
	 * 예약 취소 (실제 결제 연동 없이, 요청이 오면 바로 환불 완료로 처리)
	 * 1. 예약을 잠그고 읽는다. 없거나 다른 회원의 예약이면 404 RESERVATION_NOT_FOUND
	 * 2. 이미 취소했으면 409 ALREADY_CANCELLED, 열차가 출발했으면 409 ALREADY_DEPARTED
	 * 3. 결제했으면(예약확정) 출발까지 남은 시간에 따라 환불 (ReservationTimePolicy), 결제 → 환불, 승차권 → 취소
	 * 4. 예약, 예약상세 → 예약취소 (좌석은 바로 다시 예약할 수 있다)
	 */
	@Transactional
	public CancelResponse cancel(Integer reservationId, CancelRequest request) {
		// 1. 예약 잠금: 결제와 취소가 동시에 들어와도 차례로 처리된다
		Reservation reservation = reservationRepository.findByIdForUpdate(reservationId)
				.filter(found -> found.getMemberId().equals(request.memberId()))
				.orElseThrow(() -> new BusinessException(ErrorCode.RESERVATION_NOT_FOUND));

		// 2. 취소할 수 있는지
		if (reservation.isCancelled()) {
			throw new BusinessException(ErrorCode.ALREADY_CANCELLED);
		}
		LocalDateTime now = LocalDateTime.now();
		LocalDateTime departureAt = reservationRepository.findDepartureAt(reservationId);
		if (ReservationTimePolicy.isDeparted(departureAt, now)) {
			throw new BusinessException(ErrorCode.ALREADY_DEPARTED);
		}

		List<ReservationDetail> details =
				reservationDetailRepository.findByReservationIdOrderByReservationDetailIdAsc(reservationId);

		// 3. 결제했으면 환불 (환불 금액이 0원이어도 환불 기록을 남긴다)
		BigDecimal refundAmount = BigDecimal.ZERO;
		if (reservation.isConfirmed()) {
			refundAmount = refund(reservationId, departureAt, now);
			cancelTickets(details);
		}

		// 4. 예약, 예약상세 취소
		cancelReservation(reservation, details);

		return CancelResponse.of(reservation.getReservationStatus(), refundAmount);
	}

	/**
	 * 자동 취소: 출발 10분 전까지 결제하지 않은 예약대기 예약을 예약취소로 바꾼다.
	 * ReservationExpiryScheduler 가 1분마다 부른다. 취소한 건수를 돌려준다.
	 */
	@Transactional
	public int cancelExpired() {
		LocalDateTime now = LocalDateTime.now();
		int count = 0;
		for (Integer reservationId : reservationRepository.findExpiredPendingIds(ReservationTimePolicy.closedUntil(now))) {
			// 잠그고 다시 확인: 그 사이 결제·취소된 예약은 건드리지 않는다
			Reservation reservation = reservationRepository.findByIdForUpdate(reservationId).orElse(null);
			if (reservation == null || !reservation.isPending()) {
				continue;
			}
			cancelReservation(reservation,
					reservationDetailRepository.findByReservationIdOrderByReservationDetailIdAsc(reservationId));
			count++;
		}
		if (count > 0) {
			log.info("결제 마감이 지난 예약 {}건을 자동 취소했습니다.", count);
		}
		return count;
	}

	private BigDecimal refund(Integer reservationId, LocalDateTime departureAt, LocalDateTime now) {
		Payment payment = paymentRepository.findFirstByReservationIdOrderByPaymentIdDesc(reservationId)
				.orElseThrow(() -> new IllegalStateException("예약확정인데 결제가 없습니다: " + reservationId));

		BigDecimal refundAmount = ReservationTimePolicy.refundAmount(payment.getPaymentAmount(), departureAt, now);
		refundRepository.save(Refund.complete(payment.getPaymentId(), refundAmount, now));

		payment.refund();
		paymentRepository.save(payment);                // ID가 있으므로 UPDATE
		return refundAmount;
	}

	private void cancelTickets(List<ReservationDetail> details) {
		List<Ticket> tickets = ticketRepository.findByReservationDetailIdIn(
				details.stream().map(ReservationDetail::getReservationDetailId).toList());
		tickets.forEach(Ticket::cancel);
		ticketRepository.saveAll(tickets);              // ID가 있으므로 UPDATE
	}

	private void cancelReservation(Reservation reservation, List<ReservationDetail> details) {
		reservation.cancel();
		reservationRepository.save(reservation);        // ID가 있으므로 UPDATE
		details.forEach(ReservationDetail::cancel);
		reservationDetailRepository.saveAll(details);   // ID가 있으므로 UPDATE
	}
}
