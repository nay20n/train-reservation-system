package com.train.reservation.payment;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * refund 테이블 한 행 (환불).
 * 다른 테이블은 객체 대신 ID(FK)로 참조한다.
 */
@Getter
@Table("refund")
@NoArgsConstructor(access = AccessLevel.PROTECTED) // Spring Data JDBC가 DB에서 읽어올 때 사용
public class Refund {

	/** 환불 완료 (명세에 없는 내부 값이라 영어) */
	public static final String STATUS_COMPLETED = "COMPLETED";

	@Id
	private Integer refundId;           // refund_id: 환불 식별자
	private Integer paymentId;          // payment_id: 결제 식별자 (FK)
	private BigDecimal refundAmount;    // refund_amount: 환불 금액
	private String refundStatus;        // refund_status: 환불 상태
	private LocalDateTime requestedAt;  // requested_at: 환불 요청일시
	private LocalDateTime refundedAt;   // refunded_at: 환불 완료일시

	/**
	 * 예약 취소할 때 환불 기록. 실제 결제 연동이 없어서 요청과 동시에 완료로 만든다.
	 * refundId는 비워두면 save() 할 때 DB가 번호를 붙여준다.
	 */
	public static Refund complete(Integer paymentId, BigDecimal refundAmount, LocalDateTime now) {
		Refund refund = new Refund();
		refund.paymentId = paymentId;
		refund.refundAmount = refundAmount;
		refund.refundStatus = STATUS_COMPLETED;
		refund.requestedAt = now;
		refund.refundedAt = now;
		return refund;
	}
}
