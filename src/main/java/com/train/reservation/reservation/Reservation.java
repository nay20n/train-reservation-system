package com.train.reservation.reservation;

import java.time.LocalDateTime;

import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * reservation 테이블 한 행 (예약).
 * 다른 테이블은 객체 대신 ID(FK)로 참조한다.
 */
@Getter
@Table("reservation")
@NoArgsConstructor(access = AccessLevel.PROTECTED) // Spring Data JDBC가 DB에서 읽어올 때 사용
public class Reservation {

	/** 예약하기 직후 상태 (결제 전) */
	public static final String STATUS_PENDING = "예약대기";
	/** 결제 완료 후 상태 */
	public static final String STATUS_CONFIRMED = "예약확정";
	/** 예약 취소 후 상태 */
	public static final String STATUS_CANCELLED = "예약취소";

	@Id
	private Integer reservationId;          // reservation_id: 예약 식별자
	private Integer memberId;               // member_id: 회원 식별자 (FK)
	private String reservationCode;         // reservation_code: 예약번호
	private LocalDateTime reservationDate;  // reservation_date: 예약생성일시
	private String reservationStatus;       // reservation_status: 예약상태

	/**
	 * 예약하기용 생성 메서드.
	 * reservationId는 비워두면 save() 할 때 DB가 번호를 붙여준다.
	 */
	public static Reservation create(Integer memberId, String reservationCode, LocalDateTime reservationDate) {
		Reservation reservation = new Reservation();
		reservation.memberId = memberId;
		reservation.reservationCode = reservationCode;
		reservation.reservationDate = reservationDate;
		reservation.reservationStatus = STATUS_PENDING;
		return reservation;
	}

	/** 결제 완료 → 예약확정 */
	public void confirm() {
		this.reservationStatus = STATUS_CONFIRMED;
	}

	/** 예약 취소 (직접 취소, 또는 결제 마감까지 결제하지 않아 자동 취소) */
	public void cancel() {
		this.reservationStatus = STATUS_CANCELLED;
	}

	public boolean isPending() {
		return STATUS_PENDING.equals(reservationStatus);
	}

	public boolean isConfirmed() {
		return STATUS_CONFIRMED.equals(reservationStatus);
	}

	public boolean isCancelled() {
		return STATUS_CANCELLED.equals(reservationStatus);
	}
}
