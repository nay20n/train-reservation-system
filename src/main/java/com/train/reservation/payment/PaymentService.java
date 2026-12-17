package com.train.reservation.payment;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.train.reservation.global.exception.BusinessException;
import com.train.reservation.global.exception.ErrorCode;
import com.train.reservation.payment.dto.PaymentRequest;
import com.train.reservation.payment.dto.PaymentResponse;
import com.train.reservation.reservation.Reservation;
import com.train.reservation.reservation.ReservationDetail;
import com.train.reservation.reservation.ReservationDetailRepository;
import com.train.reservation.reservation.ReservationRepository;
import com.train.reservation.reservation.ReservationTimePolicy;
import com.train.reservation.reservation.Ticket;
import com.train.reservation.reservation.TicketRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class PaymentService {

	private final ReservationRepository reservationRepository;
	private final ReservationDetailRepository reservationDetailRepository;
	private final PaymentRepository paymentRepository;
	private final TicketRepository ticketRepository;

	/**
	 * 결제하기 (실제 결제 연동 없이, 요청이 오면 결제 완료로 처리)
	 * 1. 예약을 잠그고 읽는다. 없거나 다른 회원의 예약이면 404 RESERVATION_NOT_FOUND
	 * 2. 취소된 예약이면 409 RESERVATION_CANCELLED, 이미 결제했으면 409 ALREADY_PAID
	 *    출발 10분 전이 지났으면 409 RESERVATION_CLOSED (곧 자동 취소된다)
	 * 3. 금액 = 예약할 때 확정된 승객별 운임(reservation_detail.fare_amount)의 합
	 * 4. payment 저장(결제완료) → 예약, 예약상세를 예약확정으로 → 승객마다 승차권 발급
	 */
	@Transactional
	public PaymentResponse pay(Integer reservationId, PaymentRequest request) {
		// 1. 예약 잠금 (SELECT ... FOR UPDATE): 결제 버튼을 두 번 눌러도 두 번째 요청은 기다렸다가 ALREADY_PAID
		//    다른 회원의 예약은 있다는 사실도 알려주지 않으려고 없는 예약과 같이 404
		Reservation reservation = reservationRepository.findByIdForUpdate(reservationId)
				.filter(found -> found.getMemberId().equals(request.memberId()))
				.orElseThrow(() -> new BusinessException(ErrorCode.RESERVATION_NOT_FOUND));

		// 2. 결제할 수 있는 상태인지
		if (Reservation.STATUS_CANCELLED.equals(reservation.getReservationStatus())) {
			throw new BusinessException(ErrorCode.RESERVATION_CANCELLED);
		}
		if (Reservation.STATUS_CONFIRMED.equals(reservation.getReservationStatus())) {
			throw new BusinessException(ErrorCode.ALREADY_PAID);
		}
		LocalDateTime now = LocalDateTime.now();
		if (ReservationTimePolicy.isClosed(reservationRepository.findDepartureAt(reservationId), now)) {
			throw new BusinessException(ErrorCode.RESERVATION_CLOSED);
		}

		// 3. 금액: 운임표(fare)가 그 사이 바뀌었어도 예약할 때 금액 그대로
		List<ReservationDetail> details =
				reservationDetailRepository.findByReservationIdOrderByReservationDetailIdAsc(reservationId);
		BigDecimal amount = details.stream()
				.map(ReservationDetail::getFareAmount)
				.reduce(BigDecimal.ZERO, BigDecimal::add);

		// 4. 저장
		Payment payment = paymentRepository.save(
				Payment.complete(reservationId, amount, request.paymentMethod(), now));

		reservation.confirm();
		reservationRepository.save(reservation);           // ID가 있으므로 UPDATE

		details.forEach(ReservationDetail::confirm);
		reservationDetailRepository.saveAll(details);      // ID가 있으므로 UPDATE

		ticketRepository.saveAll(details.stream()
				.map(detail -> Ticket.issue(detail.getReservationDetailId(), now))
				.toList());

		return PaymentResponse.of(payment, reservation);
	}
}
