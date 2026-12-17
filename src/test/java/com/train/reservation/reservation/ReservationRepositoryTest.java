package com.train.reservation.reservation;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jdbc.test.autoconfigure.DataJdbcTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * ReservationRepository.findMaxReservationCode 테스트 (로컬 MySQL 사용)
 *
 * 실제 예약과 겹치지 않게 2099년 날짜의 예약번호를 쓴다.
 * 테스트가 끝나면 롤백되어 데이터는 남지 않는다. (AUTO_INCREMENT 번호는 건너뛸 수 있음)
 */
@DataJdbcTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class ReservationRepositoryTest {

	@Autowired
	ReservationRepository reservationRepository;

	@Autowired
	JdbcTemplate jdbcTemplate;

	Integer memberId;

	@BeforeEach
	void setUp() {
		jdbcTemplate.update("INSERT INTO member (login_id, password, name, phone, member_status) "
				+ "VALUES ('test_reserve01', 'encoded-password', '홍길동', NULL, 'ACTIVE')");
		memberId = jdbcTemplate.queryForObject("SELECT LAST_INSERT_ID()", Integer.class);
	}

	@Test
	@DisplayName("그날 예약번호 중 가장 큰 번호가 나온다 (다른 날 번호는 무시)")
	void findMaxReservationCode() {
		// given
		save("R20991231-0001");
		save("R20991231-0003");
		save("R20991231-0002");
		save("R20991230-0009"); // 전날

		// when
		String maxCode = reservationRepository.findMaxReservationCode("R20991231-");

		// then
		assertThat(maxCode).isEqualTo("R20991231-0003");
	}

	@Test
	@DisplayName("그날 예약이 없으면 null")
	void noReservationToday() {
		assertThat(reservationRepository.findMaxReservationCode("R20991229-")).isNull();
	}

	@Test
	@DisplayName("예약 저장: ID는 DB가 붙이고, 상태는 예약대기")
	void saveReservation() {
		Reservation saved = save("R20991231-0001");

		assertThat(saved.getReservationId()).isNotNull();
		Reservation found = reservationRepository.findById(saved.getReservationId()).orElseThrow();
		assertThat(found.getReservationCode()).isEqualTo("R20991231-0001");
		assertThat(found.getReservationStatus()).isEqualTo("예약대기");
		assertThat(found.getMemberId()).isEqualTo(memberId);
	}

	private Reservation save(String reservationCode) {
		return reservationRepository.save(Reservation.create(memberId, reservationCode, LocalDateTime.now()));
	}
}
