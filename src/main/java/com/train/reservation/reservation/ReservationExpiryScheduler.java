package com.train.reservation.reservation;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import lombok.RequiredArgsConstructor;

/**
 * 1분마다 결제 마감(출발 10분 전)이 지난 예약대기 예약을 자동으로 취소한다.
 * 서버가 켜져 있을 때만 동작한다. (@EnableScheduling 은 global/config/SchedulingConfig)
 */
@Component
@RequiredArgsConstructor
public class ReservationExpiryScheduler {

	private final ReservationCancelService reservationCancelService;

	@Scheduled(fixedDelay = 60_000, initialDelay = 60_000)
	public void cancelExpiredReservations() {
		reservationCancelService.cancelExpired();
	}
}
