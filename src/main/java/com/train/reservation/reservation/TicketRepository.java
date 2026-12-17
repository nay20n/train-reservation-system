package com.train.reservation.reservation;

import org.springframework.data.repository.ListCrudRepository;

/**
 * ticket 테이블 접근.
 */
public interface TicketRepository extends ListCrudRepository<Ticket, Integer> {
}
