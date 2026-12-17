package com.train.reservation.reservation;

import java.math.BigDecimal;

/**
 * 예약 상세 쿼리 결과 한 행 (ReservationRepository.findPassengers): 승객 1명
 * fareAmount: 예약 당시 운임 (reservation_detail.fare_amount)
 * ticketStatus: 결제 전이면 null (승차권이 아직 없음)
 */
public record ReservationPassengerRow(
		String passengerName,
		Integer carNo,
		String seatNo,
		String seatClass,
		BigDecimal fareAmount,
		String ticketStatus) {
}
