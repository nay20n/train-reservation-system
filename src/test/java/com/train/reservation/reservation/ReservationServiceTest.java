package com.train.reservation.reservation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.BeanUtils;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.jdbc.core.JdbcAggregateOperations;
import org.springframework.data.relational.core.conversion.DbAction;
import org.springframework.data.relational.core.conversion.DbActionExecutionException;
import org.springframework.test.util.ReflectionTestUtils;

import com.train.reservation.global.exception.BusinessException;
import com.train.reservation.global.exception.ErrorCode;
import com.train.reservation.member.MemberRepository;
import com.train.reservation.payment.Payment;
import com.train.reservation.payment.PaymentRepository;
import com.train.reservation.payment.Refund;
import com.train.reservation.payment.RefundRepository;
import com.train.reservation.reservation.dto.PassengerRequest;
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

/**
 * ReservationService 테스트 (DB 사용 안 함)
 *
 * 기본 상황: 회원 1, 운행 101(열차 1번, 30일 뒤 운행), 서울(1, 정차 1, 06:00 출발) → 부산(4, 정차 4)
 *   좌석 110 일반실, 101 특실 / 운임 일반실 59800, 특실 83700
 */
@ExtendWith(MockitoExtension.class)
class ReservationServiceTest {

	@Mock TrainRunRepository trainRunRepository;
	@Mock MemberRepository memberRepository;
	@Mock TrainStopRepository trainStopRepository;
	@Mock SeatRepository seatRepository;
	@Mock FareRepository fareRepository;
	@Mock ReservationRepository reservationRepository;
	@Mock PassengerRepository passengerRepository;
	@Mock ReservationDetailRepository reservationDetailRepository;
	@Mock PaymentRepository paymentRepository;
	@Mock RefundRepository refundRepository;
	@Mock JdbcAggregateOperations jdbcAggregateOperations;

	@InjectMocks
	ReservationService reservationService;

	/** 오늘 날짜의 예약번호 앞부분: R20261217- */
	static final String TODAY_PREFIX = "R" + LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE) + "-";

	@Test
	@DisplayName("예약 성공: 금액은 좌석 등급별 운임의 합, 상태는 예약대기, 승객마다 예약상세 저장")
	void reserve() {
		// given
		givenUntilFares(List.of(seat(110, 1, "일반실", "AVAILABLE"), seat(101, 1, "특실", "AVAILABLE")));
		givenSave(null);

		// when
		ReservationResponse response = reservationService.reserve(request(
				passenger("홍길동", 110), passenger("김철수", 101)));

		// then: 응답
		assertThat(response.reservationId()).isEqualTo(5001);
		assertThat(response.reservationCode()).isEqualTo(TODAY_PREFIX + "0001");
		assertThat(response.reservationStatus()).isEqualTo("예약대기");
		assertThat(response.totalAmount()).isEqualByComparingTo("143500"); // 59800 + 83700
		assertThat(response.totalAmount().scale()).isZero();               // 143500.00 이 아니라 143500

		// then: 승객 2명, 예약상세 2건
		ArgumentCaptor<Passenger> passengers = ArgumentCaptor.forClass(Passenger.class);
		verify(passengerRepository, times(2)).save(passengers.capture());
		assertThat(passengers.getAllValues()).extracting(Passenger::getPassengerName)
				.containsExactly("홍길동", "김철수");

		ArgumentCaptor<ReservationDetail> details = ArgumentCaptor.forClass(ReservationDetail.class);
		verify(reservationDetailRepository, times(2)).save(details.capture());
		ReservationDetail first = details.getAllValues().get(0);
		assertThat(first.getReservationId()).isEqualTo(5001);
		assertThat(first.getTrainRunId()).isEqualTo(101);
		assertThat(first.getSeatId()).isEqualTo(110);
		assertThat(first.getFareId()).isEqualTo(141);
		assertThat(first.getDepartureStationId()).isEqualTo(1);
		assertThat(first.getArrivalStationId()).isEqualTo(4);
		assertThat(first.getFareAmount()).isEqualByComparingTo("59800");
		assertThat(first.getDetailStatus()).isEqualTo("예약대기");
		assertThat(details.getAllValues().get(1).getFareId()).isEqualTo(142);
	}

	@Test
	@DisplayName("예약번호: 그날 마지막 번호가 0007이면 0008")
	void nextReservationCode() {
		givenUntilFares(List.of(seat(110, 1, "일반실", "AVAILABLE")));
		givenSave(TODAY_PREFIX + "0007");

		ReservationResponse response = reservationService.reserve(request(passenger("홍길동", 110)));

		assertThat(response.reservationCode()).isEqualTo(TODAY_PREFIX + "0008");
	}

	@Test
	@DisplayName("예약번호가 겹치면(UNIQUE 위반) 다음 순번으로 다시 저장한다")
	void retryWhenCodeDuplicated() {
		givenUntilFares(List.of(seat(110, 1, "일반실", "AVAILABLE")));
		given(reservationRepository.findMaxReservationCode(TODAY_PREFIX)).willReturn(null);
		givenSavePassengers();
		// 첫 번째 저장(0001)은 다른 사람이 먼저 써서 실패, 두 번째(0002)는 성공
		AtomicInteger tryCount = new AtomicInteger();
		given(jdbcAggregateOperations.insert(any(Reservation.class))).willAnswer(invocation -> {
			if (tryCount.incrementAndGet() == 1) {
				throw new DbActionExecutionException(mock(DbAction.class), new DuplicateKeyException("duplicate"));
			}
			return withId(invocation.getArgument(0), "reservationId", 5001);
		});

		ReservationResponse response = reservationService.reserve(request(passenger("홍길동", 110)));

		assertThat(response.reservationCode()).isEqualTo(TODAY_PREFIX + "0002");
		assertThat(tryCount.get()).isEqualTo(2);
	}

	@Test
	@DisplayName("같은 좌석을 두 번 고르면 400 INVALID_INPUT, DB는 보지 않는다")
	void duplicatedSeat() {
		assertError(request(passenger("홍길동", 110), passenger("김철수", 110)), ErrorCode.INVALID_INPUT);

		verifyNoInteractions(trainRunRepository, jdbcAggregateOperations);
	}

	@Test
	@DisplayName("출발역과 도착역이 같으면 400 INVALID_INPUT")
	void sameStation() {
		ReservationRequest request = new ReservationRequest(1, 101, 1, 1, List.of(passenger("홍길동", 110)));

		assertError(request, ErrorCode.INVALID_INPUT);
		verifyNoInteractions(trainRunRepository);
	}

	@Test
	@DisplayName("없는 운행이면 404 TRAIN_RUN_NOT_FOUND")
	void trainRunNotFound() {
		given(trainRunRepository.findByIdForUpdate(101)).willReturn(Optional.empty());

		assertError(request(passenger("홍길동", 110)), ErrorCode.TRAIN_RUN_NOT_FOUND);
		verifyNoInteractions(jdbcAggregateOperations);
	}

	@Test
	@DisplayName("취소된 운행이면 400 INVALID_INPUT")
	void canceledRun() {
		given(trainRunRepository.findByIdForUpdate(101)).willReturn(Optional.of(trainRun("CANCELED")));

		assertError(request(passenger("홍길동", 110)), ErrorCode.INVALID_INPUT);
	}

	@Test
	@DisplayName("없는 회원이면 400 INVALID_INPUT")
	void memberNotFound() {
		given(trainRunRepository.findByIdForUpdate(101)).willReturn(Optional.of(trainRun("SCHEDULED")));
		given(memberRepository.existsById(1)).willReturn(false);

		assertError(request(passenger("홍길동", 110)), ErrorCode.INVALID_INPUT);
	}

	@Test
	@DisplayName("반대 방향(도착역이 출발역보다 먼저)이면 400 INVALID_INPUT")
	void reverseDirection() {
		given(trainRunRepository.findByIdForUpdate(101)).willReturn(Optional.of(trainRun("SCHEDULED")));
		given(memberRepository.existsById(1)).willReturn(true);
		given(trainStopRepository.findByTrainRunIdAndStationId(101, 4)).willReturn(Optional.of(trainStop(4)));
		given(trainStopRepository.findByTrainRunIdAndStationId(101, 1)).willReturn(Optional.of(trainStop(1)));

		// 부산(4) → 서울(1): 운행 101은 서울 → 부산 방향
		ReservationRequest request = new ReservationRequest(1, 101, 4, 1, List.of(passenger("홍길동", 110)));

		assertError(request, ErrorCode.INVALID_INPUT);
	}

	@Test
	@DisplayName("운행이 서지 않는 역이면 400 INVALID_INPUT")
	void stationNotOnRoute() {
		given(trainRunRepository.findByIdForUpdate(101)).willReturn(Optional.of(trainRun("SCHEDULED")));
		given(memberRepository.existsById(1)).willReturn(true);
		given(trainStopRepository.findByTrainRunIdAndStationId(101, 1)).willReturn(Optional.empty());

		assertError(request(passenger("홍길동", 110)), ErrorCode.INVALID_INPUT);
	}

	@Test
	@DisplayName("출발 10분 전이 지났으면 409 RESERVATION_CLOSED, 좌석은 보지 않는다")
	void reservationClosed() {
		// given: 5분 뒤 출발하는 운행
		LocalDateTime departureAt = LocalDateTime.now().plusMinutes(5);
		given(trainRunRepository.findByIdForUpdate(101))
				.willReturn(Optional.of(trainRun("SCHEDULED", departureAt.toLocalDate())));
		given(memberRepository.existsById(1)).willReturn(true);
		given(trainStopRepository.findByTrainRunIdAndStationId(101, 1))
				.willReturn(Optional.of(trainStop(1, departureAt.toLocalTime())));
		given(trainStopRepository.findByTrainRunIdAndStationId(101, 4)).willReturn(Optional.of(trainStop(4)));

		assertError(request(passenger("홍길동", 110)), ErrorCode.RESERVATION_CLOSED);
		verifyNoInteractions(seatRepository, jdbcAggregateOperations);
	}

	@Test
	@DisplayName("출발 10분 전이 남아 있으면 예약할 수 있다 (11분 뒤 출발)")
	void reservationJustBeforeClose() {
		LocalDateTime departureAt = LocalDateTime.now().plusMinutes(11);
		given(trainRunRepository.findByIdForUpdate(101))
				.willReturn(Optional.of(trainRun("SCHEDULED", departureAt.toLocalDate())));
		given(memberRepository.existsById(1)).willReturn(true);
		given(trainStopRepository.findByTrainRunIdAndStationId(101, 1))
				.willReturn(Optional.of(trainStop(1, departureAt.toLocalTime())));
		given(trainStopRepository.findByTrainRunIdAndStationId(101, 4)).willReturn(Optional.of(trainStop(4)));
		given(seatRepository.findAllById(List.of(110))).willReturn(List.of(seat(110, 1, "일반실", "AVAILABLE")));
		given(reservationDetailRepository.findReservedSeatIds(101, 1, 4)).willReturn(List.of());
		given(fareRepository.findByDepartureStationIdAndArrivalStationIdOrderByFareAmountAsc(1, 4))
				.willReturn(List.of(fare(141, "일반실", "59800.00")));
		givenSave(null);

		assertThat(reservationService.reserve(request(passenger("홍길동", 110))).reservationStatus()).isEqualTo("예약대기");
	}

	@Test
	@DisplayName("고장 좌석이면 400 INVALID_INPUT")
	void brokenSeat() {
		givenUntilSection();
		given(seatRepository.findAllById(List.of(112))).willReturn(List.of(seat(112, 1, "일반실", "BROKEN")));

		assertError(request(passenger("홍길동", 112)), ErrorCode.INVALID_INPUT);
	}

	@Test
	@DisplayName("다른 열차의 좌석이면 400 INVALID_INPUT")
	void seatOfOtherTrain() {
		givenUntilSection();
		given(seatRepository.findAllById(List.of(201))).willReturn(List.of(seat(201, 2, "특실", "AVAILABLE")));

		assertError(request(passenger("홍길동", 201)), ErrorCode.INVALID_INPUT);
	}

	@Test
	@DisplayName("없는 좌석이면 400 INVALID_INPUT")
	void seatNotFound() {
		givenUntilSection();
		given(seatRepository.findAllById(List.of(9999))).willReturn(List.of());

		assertError(request(passenger("홍길동", 9999)), ErrorCode.INVALID_INPUT);
	}

	@Test
	@DisplayName("다른 사람이 먼저 예약한 좌석이 하나라도 있으면 409 SEAT_ALREADY_RESERVED, 아무것도 저장하지 않는다")
	void seatAlreadyReserved() {
		givenUntilSection();
		given(seatRepository.findAllById(List.of(110, 111))).willReturn(List.of(
				seat(110, 1, "일반실", "AVAILABLE"), seat(111, 1, "일반실", "AVAILABLE")));
		given(reservationDetailRepository.findReservedSeatIds(101, 1, 4)).willReturn(List.of(111));

		assertError(request(passenger("홍길동", 110), passenger("김철수", 111)), ErrorCode.SEAT_ALREADY_RESERVED);

		verifyNoInteractions(jdbcAggregateOperations, passengerRepository);
		verify(reservationDetailRepository, never()).save(any());
	}

	@Test
	@DisplayName("구간에 그 좌석 등급 운임이 없으면 400 INVALID_INPUT, 아무것도 저장하지 않는다")
	void fareNotFound() {
		givenUntilSection();
		given(seatRepository.findAllById(List.of(101))).willReturn(List.of(seat(101, 1, "특실", "AVAILABLE")));
		given(reservationDetailRepository.findReservedSeatIds(101, 1, 4)).willReturn(List.of());
		given(fareRepository.findByDepartureStationIdAndArrivalStationIdOrderByFareAmountAsc(1, 4))
				.willReturn(List.of(fare(141, "일반실", "59800.00"))); // 특실 운임 없음

		assertError(request(passenger("홍길동", 101)), ErrorCode.INVALID_INPUT);
		verifyNoInteractions(jdbcAggregateOperations);
	}

	@Test
	@DisplayName("내 예약 목록: 쿼리 결과를 순서 그대로 응답으로 바꾸고, 금액은 소수점 없이")
	void getMyReservations() {
		given(reservationRepository.findSummariesByMemberId(1)).willReturn(List.of(
				new ReservationSummaryRow(5002, "R20261202-0001", "예약대기", "KTX 003", LocalDate.of(2026, 12, 2),
						"서울", LocalTime.of(9, 0), "대전", LocalTime.of(9, 58), 1, new BigDecimal("23700.00")),
				new ReservationSummaryRow(5001, "R20261201-0001", "예약확정", "KTX 001", LocalDate.of(2026, 12, 1),
						"서울", LocalTime.of(6, 0), "부산", LocalTime.of(8, 40), 2, new BigDecimal("119600.00"))));

		List<ReservationSummaryResponse> result = reservationService.getMyReservations(1);

		assertThat(result).extracting(ReservationSummaryResponse::reservationId).containsExactly(5002, 5001);
		ReservationSummaryResponse second = result.get(1);
		assertThat(second.reservationCode()).isEqualTo("R20261201-0001");
		assertThat(second.departureStationName()).isEqualTo("서울");
		assertThat(second.arrivalTime()).isEqualTo(LocalTime.of(8, 40));
		assertThat(second.passengerCount()).isEqualTo(2);
		assertThat(second.totalAmount()).isEqualByComparingTo("119600");
		assertThat(second.totalAmount().scale()).isZero();
	}

	@Test
	@DisplayName("예약이 없으면 빈 목록")
	void noReservations() {
		given(reservationRepository.findSummariesByMemberId(1)).willReturn(List.of());

		assertThat(reservationService.getMyReservations(1)).isEmpty();
	}

	@Test
	@DisplayName("예약 상세(결제 후): 예약 정보 + 승객별 좌석·운임·승차권 + 결제 정보, 금액은 소수점 없이")
	void getReservationPaid() {
		given(reservationRepository.findSummaryByIdAndMemberId(5001, 1)).willReturn(Optional.of(summary("예약확정")));
		given(reservationRepository.findPassengers(5001)).willReturn(List.of(
				new ReservationPassengerRow("홍길동", 2, "1A", "일반실", new BigDecimal("59800.00"), "발권"),
				new ReservationPassengerRow("김철수", 1, "1A", "특실", new BigDecimal("83700.00"), "발권")));
		given(paymentRepository.findFirstByReservationIdOrderByPaymentIdDesc(5001))
				.willReturn(Optional.of(payment("카드", "143500.00", "결제완료")));

		ReservationDetailResponse result = reservationService.getReservation(5001, 1);

		assertThat(result.reservationId()).isEqualTo(5001);
		assertThat(result.reservationCode()).isEqualTo("R20261201-0001");
		assertThat(result.reservationStatus()).isEqualTo("예약확정");
		assertThat(result.trainNo()).isEqualTo("KTX 001");
		assertThat(result.departureTime()).isEqualTo(LocalTime.of(6, 0));
		assertThat(result.arrivalStationName()).isEqualTo("부산");

		assertThat(result.passengers()).extracting("passengerName").containsExactly("홍길동", "김철수");
		assertThat(result.passengers().get(1).seatClass()).isEqualTo("특실");
		assertThat(result.passengers().get(1).fareAmount()).isEqualByComparingTo("83700");
		assertThat(result.passengers().get(1).fareAmount().scale()).isZero();
		assertThat(result.passengers().get(1).ticketStatus()).isEqualTo("발권");

		assertThat(result.payment().paymentMethod()).isEqualTo("카드");
		assertThat(result.payment().paymentAmount()).isEqualByComparingTo("143500");
		assertThat(result.payment().paymentAmount().scale()).isZero();
		assertThat(result.payment().paymentStatus()).isEqualTo("결제완료");
		assertThat(result.payment().refundAmount()).isNull();
		assertThat(result.payment().refundedAt()).isNull();
	}

	@Test
	@DisplayName("예약 상세(취소·환불 후): 결제 정보에 환불 금액과 환불 일시가 들어간다")
	void getReservationRefunded() {
		LocalDateTime refundedAt = LocalDateTime.of(2026, 12, 17, 16, 30);
		given(reservationRepository.findSummaryByIdAndMemberId(5001, 1)).willReturn(Optional.of(summary("예약취소")));
		given(reservationRepository.findPassengers(5001)).willReturn(List.of());
		Payment payment = payment("카드", "143500.00", "환불");
		ReflectionTestUtils.setField(payment, "paymentId", 3001);
		given(paymentRepository.findFirstByReservationIdOrderByPaymentIdDesc(5001)).willReturn(Optional.of(payment));
		given(refundRepository.findFirstByPaymentIdOrderByRefundIdDesc(3001))
				.willReturn(Optional.of(Refund.complete(3001, new BigDecimal("143500.00"), refundedAt)));

		ReservationDetailResponse result = reservationService.getReservation(5001, 1);

		assertThat(result.payment().paymentStatus()).isEqualTo("환불");
		assertThat(result.payment().refundAmount()).isEqualByComparingTo("143500");
		assertThat(result.payment().refundAmount().scale()).isZero();
		assertThat(result.payment().refundedAt()).isEqualTo(refundedAt);
	}

	@Test
	@DisplayName("예약 상세(결제 전): payment 는 null, 승차권 상태도 null")
	void getReservationNotPaid() {
		given(reservationRepository.findSummaryByIdAndMemberId(5001, 1)).willReturn(Optional.of(summary("예약대기")));
		given(reservationRepository.findPassengers(5001)).willReturn(List.of(
				new ReservationPassengerRow("홍길동", 2, "1A", "일반실", new BigDecimal("59800.00"), null)));
		given(paymentRepository.findFirstByReservationIdOrderByPaymentIdDesc(5001)).willReturn(Optional.empty());

		ReservationDetailResponse result = reservationService.getReservation(5001, 1);

		assertThat(result.reservationStatus()).isEqualTo("예약대기");
		assertThat(result.passengers().get(0).ticketStatus()).isNull();
		assertThat(result.payment()).isNull();
	}

	@Test
	@DisplayName("없는 예약이거나 다른 회원의 예약이면 404 RESERVATION_NOT_FOUND, 승객·결제는 조회하지 않는다")
	void reservationNotFound() {
		// 쿼리가 예약 ID와 회원 ID를 같이 조건으로 걸어서, 다른 회원의 예약도 빈 값이 된다
		given(reservationRepository.findSummaryByIdAndMemberId(5001, 2)).willReturn(Optional.empty());

		assertThatThrownBy(() -> reservationService.getReservation(5001, 2))
				.isInstanceOf(BusinessException.class)
				.extracting("errorCode")
				.isEqualTo(ErrorCode.RESERVATION_NOT_FOUND);

		verify(reservationRepository, never()).findPassengers(any());
		verifyNoInteractions(paymentRepository);
	}

	// ===== given 도우미 =====

	/** 운행 잠금 → 회원 → 구간 확인까지 통과 */
	private void givenUntilSection() {
		given(trainRunRepository.findByIdForUpdate(101)).willReturn(Optional.of(trainRun("SCHEDULED")));
		given(memberRepository.existsById(1)).willReturn(true);
		given(trainStopRepository.findByTrainRunIdAndStationId(101, 1)).willReturn(Optional.of(trainStop(1)));
		given(trainStopRepository.findByTrainRunIdAndStationId(101, 4)).willReturn(Optional.of(trainStop(4)));
	}

	/** 좌석 확인, 예약된 좌석 없음, 서울 → 부산 운임까지 통과 */
	private void givenUntilFares(List<Seat> seats) {
		givenUntilSection();
		given(seatRepository.findAllById(seats.stream().map(Seat::getSeatId).toList())).willReturn(seats);
		given(reservationDetailRepository.findReservedSeatIds(101, 1, 4)).willReturn(List.of());
		given(fareRepository.findByDepartureStationIdAndArrivalStationIdOrderByFareAmountAsc(1, 4))
				.willReturn(List.of(fare(141, "일반실", "59800.00"), fare(142, "특실", "83700.00")));
	}

	/** 저장: 그날 마지막 예약번호는 maxCode, 예약 ID는 5001, 승객 ID는 1부터 */
	private void givenSave(String maxCode) {
		given(reservationRepository.findMaxReservationCode(TODAY_PREFIX)).willReturn(maxCode);
		given(jdbcAggregateOperations.insert(any(Reservation.class)))
				.willAnswer(invocation -> withId(invocation.getArgument(0), "reservationId", 5001));
		givenSavePassengers();
	}

	/** 승객, 예약상세 저장: 승객 ID는 1부터 */
	private void givenSavePassengers() {
		AtomicInteger passengerId = new AtomicInteger();
		given(passengerRepository.save(any(Passenger.class)))
				.willAnswer(invocation -> withId(invocation.getArgument(0), "passengerId", passengerId.incrementAndGet()));
		given(reservationDetailRepository.save(any(ReservationDetail.class)))
				.willAnswer(invocation -> invocation.getArgument(0));
	}

	private void assertError(ReservationRequest request, ErrorCode errorCode) {
		assertThatThrownBy(() -> reservationService.reserve(request))
				.isInstanceOf(BusinessException.class)
				.extracting("errorCode")
				.isEqualTo(errorCode);
	}

	// ===== 요청, 엔티티 만들기 =====

	/** 회원 1, 운행 101, 서울(1) → 부산(4) */
	private ReservationRequest request(PassengerRequest... passengers) {
		return new ReservationRequest(1, 101, 1, 4, List.of(passengers));
	}

	private PassengerRequest passenger(String name, int seatId) {
		return new PassengerRequest(name, LocalDate.of(1995, 3, 10), seatId);
	}

	/**
	 * 엔티티는 DB에서 읽어올 때만 만들어지므로(생성자가 protected), 테스트에서는
	 * BeanUtils.instantiateClass 로 만들고 필드를 직접 채운다.
	 */
	/** 30일 뒤 운행 (예약 마감 전) */
	private TrainRun trainRun(String runStatus) {
		return trainRun(runStatus, LocalDate.now().plusDays(30));
	}

	private TrainRun trainRun(String runStatus, LocalDate runDate) {
		TrainRun trainRun = BeanUtils.instantiateClass(TrainRun.class);
		ReflectionTestUtils.setField(trainRun, "trainRunId", 101);
		ReflectionTestUtils.setField(trainRun, "trainId", 1);
		ReflectionTestUtils.setField(trainRun, "runDate", runDate);
		ReflectionTestUtils.setField(trainRun, "runStatus", runStatus);
		return trainRun;
	}

	/** 06:00 출발 */
	private TrainStop trainStop(int stopOrder) {
		return trainStop(stopOrder, LocalTime.of(6, 0));
	}

	private TrainStop trainStop(int stopOrder, LocalTime departureTime) {
		TrainStop trainStop = BeanUtils.instantiateClass(TrainStop.class);
		ReflectionTestUtils.setField(trainStop, "stopOrder", stopOrder);
		ReflectionTestUtils.setField(trainStop, "departureTime", departureTime);
		return trainStop;
	}

	private Seat seat(int seatId, int trainId, String seatClass, String seatStatus) {
		Seat seat = BeanUtils.instantiateClass(Seat.class);
		ReflectionTestUtils.setField(seat, "seatId", seatId);
		ReflectionTestUtils.setField(seat, "trainId", trainId);
		ReflectionTestUtils.setField(seat, "seatClass", seatClass);
		ReflectionTestUtils.setField(seat, "seatStatus", seatStatus);
		return seat;
	}

	/** 서울(1) → 부산(4) 운임 */
	private Fare fare(int fareId, String seatClass, String amount) {
		Fare fare = BeanUtils.instantiateClass(Fare.class);
		ReflectionTestUtils.setField(fare, "fareId", fareId);
		ReflectionTestUtils.setField(fare, "departureStationId", 1);
		ReflectionTestUtils.setField(fare, "arrivalStationId", 4);
		ReflectionTestUtils.setField(fare, "seatClass", seatClass);
		ReflectionTestUtils.setField(fare, "fareAmount", new BigDecimal(amount));
		return fare;
	}

	/** 예약 5001: KTX 001 2026-12-01 서울 06:00 → 부산 08:40 */
	private ReservationSummaryRow summary(String reservationStatus) {
		return new ReservationSummaryRow(5001, "R20261201-0001", reservationStatus, "KTX 001", LocalDate.of(2026, 12, 1),
				"서울", LocalTime.of(6, 0), "부산", LocalTime.of(8, 40), 2, new BigDecimal("143500.00"));
	}

	private Payment payment(String method, String amount, String status) {
		Payment payment = BeanUtils.instantiateClass(Payment.class);
		ReflectionTestUtils.setField(payment, "paymentMethod", method);
		ReflectionTestUtils.setField(payment, "paymentAmount", new BigDecimal(amount));
		ReflectionTestUtils.setField(payment, "paymentStatus", status);
		return payment;
	}

	/** save() 하면 DB가 ID를 붙여주는 것 흉내 */
	private <T> T withId(T entity, String idField, int id) {
		ReflectionTestUtils.setField(entity, idField, id);
		return entity;
	}
}
