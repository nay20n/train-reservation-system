package com.train.reservation.train;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jdbc.test.autoconfigure.DataJdbcTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;

/**
 * SeatRepository 테스트 (로컬 MySQL 사용)
 * 기준 데이터(db/data.sql): 열차마다 41석, 1호차 특실 9석 + 2·3호차 일반실 각 16석
 */
@DataJdbcTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class SeatRepositoryTest {

	@Autowired
	SeatRepository seatRepository;

	@Test
	@DisplayName("열차 1번 좌석: 41석이 호차, 좌석 ID 순으로 나온다")
	void findByTrainId() {
		List<Seat> seats = seatRepository.findByTrainIdOrderByCarNoAscSeatIdAsc(1);

		assertThat(seats).hasSize(41);
		assertThat(seats).extracting(Seat::getTrainId).containsOnly(1);
		assertThat(seats).extracting(Seat::getSeatId).isSorted();

		Seat first = seats.get(0);
		assertThat(first.getSeatId()).isEqualTo(101);
		assertThat(first.getCarNo()).isEqualTo(1);
		assertThat(first.getSeatNo()).isEqualTo("1A");
		assertThat(first.getSeatClass()).isEqualTo("특실");

		assertThat(seats).filteredOn(seat -> seat.getSeatClass().equals("특실")).hasSize(9);
		assertThat(seats).filteredOn(seat -> seat.getSeatClass().equals("일반실")).hasSize(32);
	}

	@Test
	@DisplayName("없는 열차면 빈 목록")
	void findByUnknownTrainId() {
		assertThat(seatRepository.findByTrainIdOrderByCarNoAscSeatIdAsc(999)).isEmpty();
	}
}
