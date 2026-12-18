package com.train.reservation.reservation;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jdbc.test.autoconfigure.DataJdbcTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * ReservationDetailRepository.findReservedSeatIds 테스트 (로컬 MySQL 사용)
 * 운행 101 정차 순서: 서울(1) 1 → 대전(2) 2 → 동대구(3) 3 → 부산(4) 4
 *
 * 예약 API가 아직 없어서 JdbcTemplate 으로 예약 데이터를 직접 넣는다.
 * 테스트가 끝나면 롤백되어 데이터는 남지 않는다. (AUTO_INCREMENT 번호는 건너뛸 수 있음)
 * 기준 데이터: 운행 101(열차 1번, 2026-12-01), 201(열차 1번, 2026-12-02), 좌석 110~113 은 열차 1번 2호차 일반실
 */
@DataJdbcTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class ReservationDetailRepositoryTest {

	@Autowired
	ReservationDetailRepository reservationDetailRepository;

	@Autowired
	JdbcTemplate jdbcTemplate;

	Integer memberId;

	@BeforeEach
	void setUp() {
		jdbcTemplate.update("INSERT INTO member (login_id, password, name, phone, member_status) "
				+ "VALUES ('test_seat01', 'encoded-password', '홍길동', NULL, 'ACTIVE')");
		memberId = lastInsertId();
	}

	@Test
	@DisplayName("예약대기·예약확정 좌석은 나오고, 예약취소 좌석과 다른 운행 좌석은 나오지 않는다")
	void findReservedSeatIds() {
		// given
		reserve(101, 110, "예약대기");
		reserve(101, 111, "예약확정");
		reserve(101, 112, "예약취소");
		reserve(201, 113, "예약확정"); // 같은 열차, 다른 날 운행

		// when
		List<Integer> seatIds = reservationDetailRepository.findReservedSeatIds(101, 1, 4);

		// then
		assertThat(seatIds).contains(110, 111);
		assertThat(seatIds).doesNotContain(112, 113);
	}

	@Test
	@DisplayName("구간이 겹칠 때만 예약된 좌석: 서울→대전 예약은 대전→부산과 안 겹치고, 서울→부산·서울→대전과는 겹친다")
	void sectionOverlap() {
		// given: 좌석 114 는 서울(1) → 대전(2) 구간만 예약
		reserve(101, 114, "예약확정", 1, 2, 121);

		// 대전(2) → 부산(4), 동대구(3) → 부산(4): 안 겹침 → 같은 좌석 예약 가능
		assertThat(reservationDetailRepository.findReservedSeatIds(101, 2, 4)).doesNotContain(114);
		assertThat(reservationDetailRepository.findReservedSeatIds(101, 3, 4)).doesNotContain(114);
		// 서울(1) → 부산(4), 서울(1) → 대전(2): 겹침
		assertThat(reservationDetailRepository.findReservedSeatIds(101, 1, 4)).contains(114);
		assertThat(reservationDetailRepository.findReservedSeatIds(101, 1, 2)).contains(114);
	}

	@Test
	@DisplayName("중간 구간이 걸쳐도 겹침: 서울→동대구 예약은 대전→부산과 겹치고, 동대구→부산과는 안 겹친다")
	void sectionPartlyOverlap() {
		// given: 좌석 116 은 서울(1) → 동대구(3)
		reserve(101, 116, "예약확정", 1, 3, 131);

		assertThat(reservationDetailRepository.findReservedSeatIds(101, 2, 4)).contains(116);
		assertThat(reservationDetailRepository.findReservedSeatIds(101, 3, 4)).doesNotContain(116);
	}

	@Test
	@DisplayName("취소됐던 좌석을 다시 예약하면 나온다 (좌석 ID는 한 번만)")
	void cancelledThenReservedAgain() {
		reserve(101, 115, "예약취소");
		reserve(101, 115, "예약대기");

		List<Integer> seatIds = reservationDetailRepository.findReservedSeatIds(101, 1, 4);

		assertThat(seatIds).contains(115);
		assertThat(seatIds).filteredOn(id -> id == 115).hasSize(1);
	}

	@Test
	@DisplayName("예약의 예약상세 목록(결제용): 그 예약 것만, 예약상세 ID 순으로")
	void findByReservationId() {
		Integer reservationId = reserve(101, 110, "예약대기");
		reserve(101, 111, "예약대기"); // 다른 예약

		List<ReservationDetail> details =
				reservationDetailRepository.findByReservationIdOrderByReservationDetailIdAsc(reservationId);

		assertThat(details).hasSize(1);
		assertThat(details.get(0).getSeatId()).isEqualTo(110);
		assertThat(details.get(0).getFareAmount()).isEqualByComparingTo("59800");
		assertThat(reservationDetailRepository.findByReservationIdOrderByReservationDetailIdAsc(-1)).isEmpty();
	}

	/** 서울(1) → 부산(4) 일반실(fare 141) 예약 1건 */
	private Integer reserve(int trainRunId, int seatId, String reservationStatus) {
		return reserve(trainRunId, seatId, reservationStatus, 1, 4, 141);
	}

	/** reservation → passenger → reservation_detail 순서로 예약 1건 (승객 1명). 예약 ID를 돌려준다 */
	private Integer reserve(int trainRunId, int seatId, String reservationStatus,
			int departureStationId, int arrivalStationId, int fareId) {
		jdbcTemplate.update("INSERT INTO reservation (member_id, reservation_code, reservation_date, reservation_status) "
				+ "VALUES (?, CONCAT('test_', UUID_SHORT()), NOW(), ?)", memberId, reservationStatus);
		Integer reservationId = lastInsertId();

		jdbcTemplate.update("INSERT INTO passenger (passenger_name, birth_date) VALUES ('test_승객', NULL)");
		Integer passengerId = lastInsertId();

		jdbcTemplate.update("INSERT INTO reservation_detail (reservation_id, passenger_id, train_run_id, seat_id, fare_id, "
				+ "departure_station_id, arrival_station_id, fare_amount, detail_status) "
				+ "VALUES (?, ?, ?, ?, ?, ?, ?, 59800.00, ?)",
				reservationId, passengerId, trainRunId, seatId, fareId,
				departureStationId, arrivalStationId, reservationStatus);
		return reservationId;
	}

	private Integer lastInsertId() {
		return jdbcTemplate.queryForObject("SELECT LAST_INSERT_ID()", Integer.class);
	}
}
