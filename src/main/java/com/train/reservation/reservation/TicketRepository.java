package com.train.reservation.reservation;

import java.util.List;

import org.springframework.data.repository.ListCrudRepository;

/**
 * ticket 테이블 접근.
 */
public interface TicketRepository extends ListCrudRepository<Ticket, Integer> {

	/** 예약상세들의 승차권 (예약 취소용): SELECT * FROM ticket WHERE reservation_detail_id IN (...) */
	List<Ticket> findByReservationDetailIdIn(List<Integer> reservationDetailIds);
}
