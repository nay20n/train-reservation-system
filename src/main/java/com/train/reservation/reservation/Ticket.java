package com.train.reservation.reservation;

import java.time.LocalDateTime;

import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * ticket 테이블 한 행 (승차권).
 * 다른 테이블은 객체 대신 ID(FK)로 참조한다.
 */
@Getter
@Table("ticket")
@NoArgsConstructor(access = AccessLevel.PROTECTED) // Spring Data JDBC가 DB에서 읽어올 때 사용
public class Ticket {

	/** 결제하면 발급되는 상태 */
	public static final String STATUS_ISSUED = "발권";
	/** 예약을 취소하면 바뀌는 상태 */
	public static final String STATUS_CANCELLED = "취소";

	@Id
	private Integer ticketId;             // ticket_id: 승차권 식별자
	private Integer reservationDetailId;  // reservation_detail_id: 예약상세 식별자 (FK)
	private LocalDateTime issuedAt;       // issued_at: 발권일시
	private String ticketStatus;          // ticket_status: 승차권 상태

	/**
	 * 결제할 때 승객(예약상세)마다 승차권 1장 발급.
	 * ticketId는 비워두면 save() 할 때 DB가 번호를 붙여준다.
	 */
	public static Ticket issue(Integer reservationDetailId, LocalDateTime issuedAt) {
		Ticket ticket = new Ticket();
		ticket.reservationDetailId = reservationDetailId;
		ticket.issuedAt = issuedAt;
		ticket.ticketStatus = STATUS_ISSUED;
		return ticket;
	}

	/** 예약 취소 → 승차권 취소 */
	public void cancel() {
		this.ticketStatus = STATUS_CANCELLED;
	}
}
