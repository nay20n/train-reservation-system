package com.train.reservation.reservation;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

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

	@Autowired
	TicketRepository ticketRepository;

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

	@Test
	@DisplayName("결제용 잠금 조회(FOR UPDATE): 예약을 읽어오고, 없는 예약이면 빈 값")
	void findByIdForUpdate() {
		Reservation saved = save("R20991231-0001");

		Reservation found = reservationRepository.findByIdForUpdate(saved.getReservationId()).orElseThrow();
		assertThat(found.getMemberId()).isEqualTo(memberId);
		assertThat(found.getReservationStatus()).isEqualTo("예약대기");

		assertThat(reservationRepository.findByIdForUpdate(-1)).isEmpty();
	}

	@Test
	@DisplayName("예약확정으로 바꿔 저장하면 UPDATE 된다 (새 행이 생기지 않음)")
	void confirmAndSave() {
		Reservation saved = save("R20991231-0001");

		saved.confirm();
		reservationRepository.save(saved);

		assertThat(reservationRepository.findById(saved.getReservationId()).orElseThrow().getReservationStatus())
				.isEqualTo("예약확정");
		assertThat(reservationRepository.findMaxReservationCode("R20991231-")).isEqualTo("R20991231-0001");
	}

	@Test
	@DisplayName("내 예약 목록: 예약 1건당 1행, 승객 수·총액 합계, 역 이름·시간, 최근 예약이 먼저")
	void findSummariesByMemberId() {
		// given: 운행 101 서울(1) 06:00 → 부산(4) 08:40, 일반실 2명 / 운행 101 서울 → 대전(2) 06:58, 특실 1명 (나중에 예약)
		Integer first = saveWithDetails("R20991231-0001", LocalDateTime.of(2099, 12, 31, 10, 0), "예약확정",
				4, 141, "59800.00", 110, 111);
		Integer second = saveWithDetails("R20991231-0002", LocalDateTime.of(2099, 12, 31, 11, 0), "예약취소",
				2, 122, "33100.00", 101);

		// when
		List<ReservationSummaryRow> rows = reservationRepository.findSummariesByMemberId(memberId);

		// then: 나중 예약이 먼저, 취소된 예약도 나온다
		assertThat(rows).extracting(ReservationSummaryRow::reservationId).containsExactly(second, first);

		ReservationSummaryRow row = rows.get(1);
		assertThat(row.reservationCode()).isEqualTo("R20991231-0001");
		assertThat(row.reservationStatus()).isEqualTo("예약확정");
		assertThat(row.trainNo()).isEqualTo("KTX 001");
		assertThat(row.runDate()).isEqualTo(LocalDate.of(2026, 12, 1));
		assertThat(row.departureStationName()).isEqualTo("서울");
		assertThat(row.departureTime()).isEqualTo(LocalTime.of(6, 0));
		assertThat(row.arrivalStationName()).isEqualTo("부산");
		assertThat(row.arrivalTime()).isEqualTo(LocalTime.of(8, 40));
		assertThat(row.passengerCount()).isEqualTo(2);
		assertThat(row.totalAmount()).isEqualByComparingTo(new BigDecimal("119600"));

		assertThat(rows.get(0).reservationStatus()).isEqualTo("예약취소");
		assertThat(rows.get(0).arrivalStationName()).isEqualTo("대전");
		assertThat(rows.get(0).arrivalTime()).isEqualTo(LocalTime.of(6, 58));
	}

	@Test
	@DisplayName("예약이 없는 회원이면 빈 목록")
	void noSummaries() {
		assertThat(reservationRepository.findSummariesByMemberId(memberId)).isEmpty();
	}

	@Test
	@DisplayName("예약 상세 윗부분: 그 회원의 예약이면 한 건, 없는 예약이거나 다른 회원의 예약이면 빈 값")
	void findSummaryById() {
		Integer reservationId = saveWithDetails("R20991231-0001", LocalDateTime.of(2099, 12, 31, 10, 0), "예약대기",
				4, 141, "59800.00", 110, 111);

		ReservationSummaryRow row = reservationRepository.findSummaryByIdAndMemberId(reservationId, memberId).orElseThrow();
		assertThat(row.reservationCode()).isEqualTo("R20991231-0001");
		assertThat(row.trainNo()).isEqualTo("KTX 001");
		assertThat(row.departureTime()).isEqualTo(LocalTime.of(6, 0));
		assertThat(row.arrivalStationName()).isEqualTo("부산");

		assertThat(reservationRepository.findSummaryByIdAndMemberId(-1, memberId)).isEmpty();
		assertThat(reservationRepository.findSummaryByIdAndMemberId(reservationId, -1)).isEmpty(); // 다른 회원
	}

	@Test
	@DisplayName("예약 상세 승객 목록: 좌석·운임은 예약상세 순서대로, 승차권이 있으면 상태, 없으면 null")
	void findPassengers() {
		// given: 좌석 110(2호차 1A 일반실), 111(2호차 1B) 예약 → 첫 번째 승객만 승차권 발급
		Integer reservationId = saveWithDetails("R20991231-0001", LocalDateTime.of(2099, 12, 31, 10, 0), "예약확정",
				4, 141, "59800.00", 110, 111);
		Integer firstDetailId = jdbcTemplate.queryForObject(
				"SELECT MIN(reservation_detail_id) FROM reservation_detail WHERE reservation_id = ?",
				Integer.class, reservationId);
		jdbcTemplate.update("INSERT INTO ticket (reservation_detail_id, issued_at, ticket_status) VALUES (?, NOW(), '발권')",
				firstDetailId);

		// when
		List<ReservationPassengerRow> rows = reservationRepository.findPassengers(reservationId);

		// then
		assertThat(rows).hasSize(2);
		ReservationPassengerRow first = rows.get(0);
		assertThat(first.passengerName()).isEqualTo("test_승객");
		assertThat(first.carNo()).isEqualTo(2);
		assertThat(first.seatNo()).isEqualTo("1A");
		assertThat(first.seatClass()).isEqualTo("일반실");
		assertThat(first.fareAmount()).isEqualByComparingTo(new BigDecimal("59800"));
		assertThat(first.ticketStatus()).isEqualTo("발권");

		assertThat(rows.get(1).seatNo()).isEqualTo("1B");
		assertThat(rows.get(1).ticketStatus()).isNull();
	}

	@Test
	@DisplayName("출발 일시: 운행 101(2026-12-01) 서울역 06:00 출발, 없는 예약이면 null")
	void findDepartureAt() {
		Integer reservationId = saveWithDetails("R20991231-0001", LocalDateTime.of(2099, 12, 31, 10, 0), "예약대기",
				4, 141, "59800.00", 110);

		assertThat(reservationRepository.findDepartureAt(reservationId)).isEqualTo(LocalDateTime.of(2026, 12, 1, 6, 0));
		assertThat(reservationRepository.findDepartureAt(-1)).isNull();
	}

	@Test
	@DisplayName("자동 취소 대상: 출발 일시가 기준 이전인 예약대기만 (예약확정, 기준 이후 출발은 제외)")
	void findExpiredPendingIds() {
		// given: 둘 다 운행 101 서울 2026-12-01 06:00 출발
		Integer pending = saveWithDetails("R20991231-0001", LocalDateTime.of(2099, 12, 31, 10, 0), "예약대기",
				4, 141, "59800.00", 110);
		Integer confirmed = saveWithDetails("R20991231-0002", LocalDateTime.of(2099, 12, 31, 10, 0), "예약확정",
				4, 141, "59800.00", 111);

		// 기준 06:00 → 06:00 출발은 마감 지남 (로컬 DB의 다른 예약도 나올 수 있어 contains 로 확인)
		assertThat(reservationRepository.findExpiredPendingIds(LocalDateTime.of(2026, 12, 1, 6, 0)))
				.contains(pending)
				.doesNotContain(confirmed);
		// 기준 05:59 → 아직 마감 전
		assertThat(reservationRepository.findExpiredPendingIds(LocalDateTime.of(2026, 12, 1, 5, 59)))
				.doesNotContain(pending, confirmed);
	}

	@Test
	@DisplayName("예약상세들의 승차권 조회 (예약 취소용)")
	void findTicketsByDetailIds() {
		Integer reservationId = saveWithDetails("R20991231-0001", LocalDateTime.of(2099, 12, 31, 10, 0), "예약확정",
				4, 141, "59800.00", 110, 111);
		List<Integer> detailIds = jdbcTemplate.queryForList(
				"SELECT reservation_detail_id FROM reservation_detail WHERE reservation_id = ? ORDER BY reservation_detail_id",
				Integer.class, reservationId);
		ticketRepository.saveAll(detailIds.stream().map(id -> Ticket.issue(id, LocalDateTime.now())).toList());

		List<Ticket> tickets = ticketRepository.findByReservationDetailIdIn(detailIds);

		assertThat(tickets).extracting(Ticket::getReservationDetailId).containsExactlyInAnyOrderElementsOf(detailIds);
		assertThat(tickets).extracting(Ticket::getTicketStatus).containsOnly("발권");
	}

	/** 운행 101, 서울(1) → arrivalStationId 예약 1건 + 좌석마다 승객·예약상세. 예약 ID를 돌려준다 */
	private Integer saveWithDetails(String code, LocalDateTime reservationDate, String status,
			int arrivalStationId, int fareId, String fareAmount, int... seatIds) {
		jdbcTemplate.update("INSERT INTO reservation (member_id, reservation_code, reservation_date, reservation_status) "
				+ "VALUES (?, ?, ?, ?)", memberId, code, reservationDate, status);
		Integer reservationId = jdbcTemplate.queryForObject("SELECT LAST_INSERT_ID()", Integer.class);

		for (int seatId : seatIds) {
			jdbcTemplate.update("INSERT INTO passenger (passenger_name, birth_date) VALUES ('test_승객', NULL)");
			Integer passengerId = jdbcTemplate.queryForObject("SELECT LAST_INSERT_ID()", Integer.class);
			jdbcTemplate.update("INSERT INTO reservation_detail (reservation_id, passenger_id, train_run_id, seat_id, fare_id, "
					+ "departure_station_id, arrival_station_id, fare_amount, detail_status) "
					+ "VALUES (?, ?, 101, ?, ?, 1, ?, ?, ?)",
					reservationId, passengerId, seatId, fareId, arrivalStationId, new BigDecimal(fareAmount), status);
		}
		return reservationId;
	}

	private Reservation save(String reservationCode) {
		return reservationRepository.save(Reservation.create(memberId, reservationCode, LocalDateTime.now()));
	}
}
