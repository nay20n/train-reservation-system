package com.train.reservation.payment;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jdbc.test.autoconfigure.DataJdbcTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * PaymentRepository 테스트 (로컬 MySQL 사용)
 * 결제 API가 아직 없어서 JdbcTemplate 으로 회원, 예약, 결제를 직접 넣는다. 테스트가 끝나면 롤백되어 남지 않는다.
 */
@DataJdbcTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class PaymentRepositoryTest {

	@Autowired
	PaymentRepository paymentRepository;

	@Autowired
	JdbcTemplate jdbcTemplate;

	Integer reservationId;

	@BeforeEach
	void setUp() {
		jdbcTemplate.update("INSERT INTO member (login_id, password, name, phone, member_status) "
				+ "VALUES ('test_payment01', 'encoded-password', '홍길동', NULL, 'ACTIVE')");
		Integer memberId = lastInsertId();
		jdbcTemplate.update("INSERT INTO reservation (member_id, reservation_code, reservation_date, reservation_status) "
				+ "VALUES (?, 'R20991231-0001', NOW(), '예약확정')", memberId);
		reservationId = lastInsertId();
	}

	@Test
	@DisplayName("결제가 여러 건이면 가장 최근 결제가 나온다")
	void findLatestPayment() {
		pay("119600.00", "계좌이체", "환불");
		pay("119600.00", "카드", "결제완료");

		Payment payment = paymentRepository.findFirstByReservationIdOrderByPaymentIdDesc(reservationId).orElseThrow();

		assertThat(payment.getPaymentMethod()).isEqualTo("카드");
		assertThat(payment.getPaymentStatus()).isEqualTo("결제완료");
		assertThat(payment.getPaymentAmount()).isEqualByComparingTo(new BigDecimal("119600"));
	}

	@Test
	@DisplayName("결제 전이면 빈 값")
	void notPaid() {
		assertThat(paymentRepository.findFirstByReservationIdOrderByPaymentIdDesc(reservationId)).isEmpty();
	}

	private void pay(String amount, String method, String status) {
		jdbcTemplate.update("INSERT INTO payment (reservation_id, payment_amount, payment_method, payment_status, paid_at) "
				+ "VALUES (?, ?, ?, ?, NOW())", reservationId, new BigDecimal(amount), method, status);
	}

	private Integer lastInsertId() {
		return jdbcTemplate.queryForObject("SELECT LAST_INSERT_ID()", Integer.class);
	}
}
