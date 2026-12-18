package com.train.reservation.reservation;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.jdbc.core.JdbcAggregateOperations;
import org.springframework.data.relational.core.conversion.DbActionExecutionException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.train.reservation.global.exception.BusinessException;
import com.train.reservation.global.exception.ErrorCode;
import com.train.reservation.member.MemberRepository;
import com.train.reservation.payment.PaymentRepository;
import com.train.reservation.payment.RefundRepository;
import com.train.reservation.reservation.dto.PassengerDetailResponse;
import com.train.reservation.reservation.dto.PassengerRequest;
import com.train.reservation.reservation.dto.PaymentInfoResponse;
import com.train.reservation.reservation.dto.ReservationDetailResponse;
import com.train.reservation.reservation.dto.ReservationRequest;
import com.train.reservation.reservation.dto.ReservationResponse;
import com.train.reservation.reservation.dto.ReservationSummaryResponse;
import com.train.reservation.train.Fare;
import com.train.reservation.train.FareRepository;
import com.train.reservation.train.Seat;
import com.train.reservation.train.SeatRepository;
import com.train.reservation.train.TrainRun;
import com.train.reservation.train.TrainRunRepository;
import com.train.reservation.train.TrainStop;
import com.train.reservation.train.TrainStopRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class ReservationService {

	/** 예약번호 날짜 부분: 20261201 */
	private static final DateTimeFormatter CODE_DATE = DateTimeFormatter.BASIC_ISO_DATE;

	/** 예약번호가 겹쳤을 때 다음 순번으로 다시 시도하는 횟수 */
	static final int CODE_MAX_TRY = 3;

	private static final String RUN_CANCELED = "CANCELED";
	private static final String SEAT_AVAILABLE = "AVAILABLE";

	private final TrainRunRepository trainRunRepository;
	private final MemberRepository memberRepository;
	private final TrainStopRepository trainStopRepository;
	private final SeatRepository seatRepository;
	private final FareRepository fareRepository;
	private final ReservationRepository reservationRepository;
	private final PassengerRepository passengerRepository;
	private final ReservationDetailRepository reservationDetailRepository;
	private final PaymentRepository paymentRepository;
	private final RefundRepository refundRepository;
	private final JdbcAggregateOperations jdbcAggregateOperations;

	/**
	 * 예약하기
	 * 1. 같은 좌석을 두 번 골랐거나 출발역 = 도착역이면 400 INVALID_INPUT
	 * 2. 운행을 잠그고 읽는다. 없으면 404 TRAIN_RUN_NOT_FOUND
	 * 3. 회원, 구간, 좌석, 운임이 올바른지 확인 (명세 표에 없는 잘못된 요청은 모두 400 INVALID_INPUT)
	 *    출발 10분 전이 지났으면 409 RESERVATION_CLOSED
	 * 4. 같은 좌석이 이 구간과 겹치게 이미 예약돼 있으면 409 SEAT_ALREADY_RESERVED (안 겹치는 구간이면 예약 가능)
	 * 5. reservation → 승객마다 passenger, reservation_detail 저장
	 * 6. 금액은 좌석 등급별 구간 운임의 합
	 */
	@Transactional
	public ReservationResponse reserve(ReservationRequest request) {
		List<PassengerRequest> passengers = request.passengers();
		List<Integer> seatIds = passengers.stream().map(PassengerRequest::seatId).toList();

		// 1. DB를 보지 않고 알 수 있는 것부터
		if (new HashSet<>(seatIds).size() != seatIds.size()) {
			throw new BusinessException(ErrorCode.INVALID_INPUT);
		}
		if (request.departureStationId().equals(request.arrivalStationId())) {
			throw new BusinessException(ErrorCode.INVALID_INPUT);
		}

		// 2. 운행 잠금 (SELECT ... FOR UPDATE) — 트랜잭션의 첫 번째 쿼리여야 한다.
		//    MySQL은 첫 조회 시점의 데이터를 계속 보여주기 때문에, 잠금을 기다린 뒤에 조회를 시작해야
		//    먼저 끝난 다른 사람의 예약이 아래 예약된 좌석 조회에 보인다.
		TrainRun trainRun = trainRunRepository.findByIdForUpdate(request.trainRunId())
				.orElseThrow(() -> new BusinessException(ErrorCode.TRAIN_RUN_NOT_FOUND));
		if (RUN_CANCELED.equals(trainRun.getRunStatus())) {
			throw new BusinessException(ErrorCode.INVALID_INPUT);
		}

		// 3. 회원, 구간, 좌석, 운임 확인
		if (!memberRepository.existsById(request.memberId())) {
			throw new BusinessException(ErrorCode.INVALID_INPUT);
		}
		Section section = validateSection(
				trainRun.getTrainRunId(), request.departureStationId(), request.arrivalStationId());
		TrainStop departure = section.departure();

		// 출발 10분 전이 지났으면 예약 마감
		LocalDateTime now = LocalDateTime.now();
		LocalDateTime departureAt = LocalDateTime.of(trainRun.getRunDate(), departure.getDepartureTime());
		if (ReservationTimePolicy.isClosed(departureAt, now)) {
			throw new BusinessException(ErrorCode.RESERVATION_CLOSED);
		}

		Map<Integer, Seat> seatById = findSeats(trainRun, seatIds);

		// 4. 이 구간과 겹치게 이미 예약된 좌석
		Set<Integer> reservedSeatIds = new HashSet<>(reservationDetailRepository.findReservedSeatIds(
				trainRun.getTrainRunId(), section.departure().getStopOrder(), section.arrival().getStopOrder()));
		if (seatIds.stream().anyMatch(reservedSeatIds::contains)) {
			throw new BusinessException(ErrorCode.SEAT_ALREADY_RESERVED);
		}

		// 승객마다 좌석 등급에 맞는 운임 (저장하기 전에 전부 확인)
		Map<String, Fare> fareBySeatClass = fareRepository
				.findByDepartureStationIdAndArrivalStationIdOrderByFareAmountAsc(
						request.departureStationId(), request.arrivalStationId())
				.stream()
				.collect(Collectors.toMap(Fare::getSeatClass, Function.identity()));
		List<Fare> fares = seatIds.stream()
				.map(seatId -> fareBySeatClass.get(seatById.get(seatId).getSeatClass()))
				.toList();
		if (fares.contains(null)) {
			throw new BusinessException(ErrorCode.INVALID_INPUT);
		}

		// 5. 저장
		Reservation reservation = saveWithNewCode(request.memberId(), now);
		BigDecimal totalAmount = BigDecimal.ZERO;
		for (int i = 0; i < passengers.size(); i++) {
			PassengerRequest p = passengers.get(i);
			Fare fare = fares.get(i);

			Passenger passenger = passengerRepository.save(Passenger.create(p.passengerName(), p.birthDate()));
			reservationDetailRepository.save(ReservationDetail.create(
					reservation.getReservationId(), passenger.getPassengerId(),
					trainRun.getTrainRunId(), p.seatId(), fare));

			// 6. 금액 합계
			totalAmount = totalAmount.add(fare.getFareAmount());
		}

		return ReservationResponse.of(reservation, totalAmount);
	}

	/**
	 * 내 예약 목록
	 * 회원의 예약을 최근 예약 순으로, 예약 1건당 1줄 (승객 수, 총액 포함)
	 * 예약이 없거나 없는 회원이면 빈 목록. 취소된 예약도 상태와 함께 나온다.
	 */
	@Transactional(readOnly = true)
	public List<ReservationSummaryResponse> getMyReservations(Integer memberId) {
		return reservationRepository.findSummariesByMemberId(memberId).stream()
				.map(ReservationSummaryResponse::from)
				.toList();
	}

	/**
	 * 예약 상세
	 * 1. 예약번호, 열차, 구간 (없는 예약이거나 다른 회원의 예약이면 404 RESERVATION_NOT_FOUND)
	 * 2. 승객별 좌석, 예약 당시 운임, 승차권 상태 (결제 전이면 승차권 상태 null)
	 * 3. 결제 정보 (결제 전이면 null), 취소해서 환불했으면 환불 금액·일시도
	 */
	@Transactional(readOnly = true)
	public ReservationDetailResponse getReservation(Integer reservationId, Integer memberId) {
		// 다른 회원의 예약은 있다는 사실도 알려주지 않으려고 없는 예약과 같이 404 (결제하기와 같은 방식)
		ReservationSummaryRow summary = reservationRepository.findSummaryByIdAndMemberId(reservationId, memberId)
				.orElseThrow(() -> new BusinessException(ErrorCode.RESERVATION_NOT_FOUND));

		List<PassengerDetailResponse> passengers = reservationRepository.findPassengers(reservationId).stream()
				.map(PassengerDetailResponse::from)
				.toList();

		PaymentInfoResponse payment = paymentRepository.findFirstByReservationIdOrderByPaymentIdDesc(reservationId)
				.map(found -> PaymentInfoResponse.of(found,
						refundRepository.findFirstByPaymentIdOrderByRefundIdDesc(found.getPaymentId()).orElse(null)))
				.orElse(null);

		return ReservationDetailResponse.of(summary, passengers, payment);
	}

	/** 승객이 타는 구간: 출발역, 도착역 정차정보 */
	private record Section(TrainStop departure, TrainStop arrival) {
	}

	/** 운행이 출발역, 도착역에 모두 서고, 출발역이 도착역보다 먼저인지. 두 역의 정차정보를 돌려준다 */
	private Section validateSection(Integer trainRunId, Integer departureStationId, Integer arrivalStationId) {
		TrainStop departure = trainStopRepository.findByTrainRunIdAndStationId(trainRunId, departureStationId)
				.orElseThrow(() -> new BusinessException(ErrorCode.INVALID_INPUT));
		TrainStop arrival = trainStopRepository.findByTrainRunIdAndStationId(trainRunId, arrivalStationId)
				.orElseThrow(() -> new BusinessException(ErrorCode.INVALID_INPUT));
		if (departure.getStopOrder() >= arrival.getStopOrder()) {
			throw new BusinessException(ErrorCode.INVALID_INPUT);
		}
		return new Section(departure, arrival);
	}

	/** 좌석이 모두 있고, 이 운행의 열차 좌석이고, 고장·점검이 아닌지 */
	private Map<Integer, Seat> findSeats(TrainRun trainRun, List<Integer> seatIds) {
		Map<Integer, Seat> seatById = seatRepository.findAllById(seatIds).stream()
				.collect(Collectors.toMap(Seat::getSeatId, Function.identity()));

		for (Integer seatId : seatIds) {
			Seat seat = seatById.get(seatId);
			if (seat == null
					|| !seat.getTrainId().equals(trainRun.getTrainId())
					|| !SEAT_AVAILABLE.equals(seat.getSeatStatus())) {
				throw new BusinessException(ErrorCode.INVALID_INPUT);
			}
		}
		return seatById;
	}

	/**
	 * 예약번호를 만들어서 reservation 저장
	 * 예약번호 = R + 예약한 날짜(yyyyMMdd) + - + 그날의 순번 4자리 (매일 0001부터)
	 *
	 * 다른 운행을 동시에 예약하면 같은 순번을 고를 수 있다. 그때는 DB의 UNIQUE(reservation_code)가 막아주고,
	 * 다음 순번으로 CODE_MAX_TRY 번까지 다시 시도한다.
	 * repository.save() 는 실패하면 트랜잭션 전체를 롤백 대상으로 표시해서 다시 시도할 수 없다.
	 * 그래서 여기만 JdbcAggregateOperations.insert() 로 직접 저장한다.
	 */
	private Reservation saveWithNewCode(Integer memberId, LocalDateTime now) {
		String prefix = "R" + now.format(CODE_DATE) + "-";
		String maxCode = reservationRepository.findMaxReservationCode(prefix);
		int nextNo = (maxCode == null) ? 1 : Integer.parseInt(maxCode.substring(prefix.length())) + 1;

		for (int i = 0; i < CODE_MAX_TRY; i++) {
			String code = prefix + String.format("%04d", nextNo + i);
			try {
				return jdbcAggregateOperations.insert(Reservation.create(memberId, code, now));
			} catch (DbActionExecutionException e) {
				if (!(e.getCause() instanceof DuplicateKeyException)) {
					throw e;
				}
				// 순번이 겹침 → 다음 순번으로 다시 시도
			}
		}
		throw new IllegalStateException("예약번호를 만들지 못했습니다: " + prefix);
	}
}
