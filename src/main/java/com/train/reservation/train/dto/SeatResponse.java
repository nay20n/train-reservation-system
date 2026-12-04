package com.train.reservation.train.dto;

import com.train.reservation.train.Seat;

/**
 * 좌석 조회 응답 한 건 (서버 → 프론트)
 * { "seatId": 301, "carNo": 3, "seatNo": "1A", "seatClass": "일반실", "seatStatus": "AVAILABLE", "reserved": false }
 * seatStatus: 좌석 자체 상태 AVAILABLE(정상) / BROKEN(고장) / MAINTENANCE(점검)
 * reserved  : 이 운행에서 이미 예약된 좌석이면 true
 * 프론트는 reserved 가 true 이거나 seatStatus 가 AVAILABLE 이 아니면 선택할 수 없게 표시한다.
 */
public record SeatResponse(
		Integer seatId,
		Integer carNo,
		String seatNo,
		String seatClass,
		String seatStatus,
		boolean reserved) {

	public static SeatResponse of(Seat seat, boolean reserved) {
		return new SeatResponse(
				seat.getSeatId(),
				seat.getCarNo(),
				seat.getSeatNo(),
				seat.getSeatClass(),
				seat.getSeatStatus(),
				reserved);
	}
}
