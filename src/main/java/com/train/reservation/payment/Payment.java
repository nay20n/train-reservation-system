package com.train.reservation.payment;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * payment 테이블 한 행 (결제).
 * 다른 테이블은 객체 대신 ID(FK)로 참조한다.
 */
@Getter
@Table("payment")
@NoArgsConstructor(access = AccessLevel.PROTECTED) // Spring Data JDBC가 DB에서 읽어올 때 사용
public class Payment {

	/** 결제 완료 상태 (실제 결제 연동 없이 요청이 오면 바로 완료) */
	public static final String STATUS_PAID = "결제완료";
	/** 예약을 취소해서 환불한 상태 (환불 금액이 0원이어도 환불 처리한 것으로 본다) */
	public static final String STATUS_REFUNDED = "환불";

	@Id
	private Integer paymentId;         // payment_id: 결제 식별자
	private Integer reservationId;     // reservation_id: 예약 식별자 (FK)
	private BigDecimal paymentAmount;  // payment_amount: 결제금액
	private String paymentMethod;      // payment_method: 결제수단
	private String paymentStatus;      // payment_status: 결제상태
	private LocalDateTime paidAt;      // paid_at: 결제완료일시

	/**
	 * 결제하기용 생성 메서드. 바로 결제완료 상태로 만든다.
	 * paymentId는 비워두면 save() 할 때 DB가 번호를 붙여준다.
	 */
	public static Payment complete(Integer reservationId, BigDecimal paymentAmount, String paymentMethod,
			LocalDateTime paidAt) {
		Payment payment = new Payment();
		payment.reservationId = reservationId;
		payment.paymentAmount = paymentAmount;
		payment.paymentMethod = paymentMethod;
		payment.paymentStatus = STATUS_PAID;
		payment.paidAt = paidAt;
		return payment;
	}

	/** 예약 취소 → 환불 */
	public void refund() {
		this.paymentStatus = STATUS_REFUNDED;
	}
}
