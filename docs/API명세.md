# API 명세

## 공통

- 주소는 모두 `/api`로 시작해요.
- 데이터는 JSON으로 주고받아요.
- 로그인하면 받는 `memberId`를 프론트가 저장해두고, 필요한 API에 같이 보내요.
- 예약 상세·결제하기·예약 취소는 `memberId`가 예약한 회원과 다르면 `404 RESERVATION_NOT_FOUND`예요. 다른 회원의 예약은 있는지도 알려주지 않아요.
- 서버는 로그인 상태를 기억하지 않아요. 로그인하지 않은 사용자를 로그인 화면으로 보내는 건 프론트에서 처리해 주세요.
- 날짜는 `2026-12-01`, 시간은 `06:00`, 일시는 `2026-12-17 16:30` 형식이에요.

### 에러 응답 형식

실패하면 HTTP 상태코드와 함께 아래 형식

```json
{ 
	"code": "SEAT_ALREADY_RESERVED", 
	"message": "이미 예약된 좌석입니다." 
}
```

| 상태코드 | 의미 |
| --- | --- |
| 400 | 입력값이 잘못됨 (빈 값, 형식 오류) |
| 401 | 로그인 실패 |
| 404 | 없는 데이터 |
| 409 | 처리할 수 없는 상태 (중복, 이미 예약됨 등) |

### 시간 정책 (예약·결제 마감, 취소, 환불)

기준 시각은 **출발 일시** = 운행 날짜 + 승객이 타는 역의 출발 시간이에요. (예: 2026-12-20 서울역 06:00)

| 무엇을 | 가능 | 불가 (에러) |
| --- | --- | --- |
| 예약하기, 결제하기 | 열차 출발 10분 전까지 | 열차 출발 10분 전 · 열차 출발 지남 → `409 RESERVATION_CLOSED` |
| 예약 취소 | 열차 출발 전까지 | 열차 출발 지남 → `409 ALREADY_DEPARTED` |

- 예: 06:00 열차 → 05:50부터 예약·결제 불가, 06:00부터 취소 불가

- 열차 출발 10분 전 · 열차 출발 지난 운행은 열차 조회 결과에 나오지 않아요.
- 열차 출발 10분 전까지 결제하지 않은 예약(`예약대기`)은 서버가 자동으로 `예약취소`로 바꿔요. (1분마다 확인)

**취소 환불**: 열차 출발 전에 취소하면 결제 금액을 **전액** 환불해요. (수수료 없음)

---

## API 목록

| # | 기능 | Method | URL |
| --- | --- | --- | --- |
| 1 | 회원가입 | POST | `/api/members` |
| 2 | 로그인 | POST | `/api/login` |
| 3 | 역 목록 | GET | `/api/stations` |
| 4 | 열차 조회 | GET | `/api/train-runs` |
| 5 | 좌석 조회 | GET | `/api/train-runs/{trainRunId}/seats?departureStationId={id}&arrivalStationId={id}` |
| 6 | 예약하기 | POST | `/api/reservations` |
| 7 | 결제하기 | POST | `/api/reservations/{reservationId}/payment` |
| 8 | 내 예약 목록 | GET | `/api/reservations?memberId={memberId}` |
| 9 | 예약 상세 | GET | `/api/reservations/{reservationId}` |
| 10 | 예약 취소 | POST | `/api/reservations/{reservationId}/cancel` |
| 11 | 아이디 중복 확인 | GET | `/api/members/check?loginId={loginId}` |

**화면 흐름**: 회원가입 → 로그인 → 열차 조회 → 좌석 선택 → 예약 → 결제 → 예약 내역 → 취소

---

## 1. 회원가입

`POST /api/members`

**요청**

```json
{
  "loginId": "train01",
  "password": "1234",
  "name": "홍길동",
  "phone": "010-1234-5678"
}
```

**응답** `201`

```json
{ "memberId": 1 }
```

- `loginId`, `password`, `name`은 필수, `phone`은 선택값이에요. (안 보내거나 `null`이어도 돼요)
- 최대 길이: `loginId` 50자, `password` 72자, `name` 50자, `phone` 20자

**에러**

| 상태 | code | 언제 |
| --- | --- | --- |
| 400 | `INVALID_INPUT` | 필수값이 비어 있거나, 최대 길이를 넘음 |
| 409 | `DUPLICATE_LOGIN_ID` | 이미 있는 아이디 |

---

## 2. 로그인

`POST /api/login`

**요청**

```json
{ "loginId": "train01", "password": "1234" }
```

**응답** `200`

```json
{ "memberId": 1, "name": "홍길동" }
```

**에러**

| 상태 | code | 언제 |
| --- | --- | --- |
| 400 | `INVALID_INPUT` | `loginId` 또는 `password`가 비어 있음 |
| 401 | `LOGIN_FAILED` | 아이디 또는 비밀번호가 틀림 (어느 쪽이 틀렸는지는 알려주지 않아요) |

---

## 3. 역 목록

`GET /api/stations`

**응답** `200`

```json
[
  { "stationId": 1, "stationName": "서울" },
  { "stationId": 2, "stationName": "대전" },
  { "stationId": 3, "stationName": "동대구" },
  { "stationId": 4, "stationName": "부산" }
]
```

---

## 4. 열차 조회

`GET /api/train-runs?departureStationId=1&arrivalStationId=4&date=2026-12-20`

**응답** `200`

```json
[
  {
    "trainRunId": 401,
    "trainNo": "KTX 001",
    "trainType": "KTX",
    "departureTime": "06:00",
    "arrivalTime": "08:40",
    "fares": [
      { "seatClass": "일반실", "fareAmount": 59800 },
      { "seatClass": "특실", "fareAmount": 83700 }
    ]
  }
]
```

- 조회 결과가 없으면 빈 배열 `[]`이에요.
- 열차 출발 10분 전 · 열차 출발 지난 운행(예약 마감)은 나오지 않아요.

**에러**

| 상태 | code | 언제 |
| --- | --- | --- |
| 400 | `INVALID_INPUT` | 파라미터가 빠졌거나 형식이 틀림 (`date`는 `2026-12-20` 형식) |
| 400 | `SAME_STATION` | 출발역과 도착역이 같음 |

---

## 5. 좌석 조회

`GET /api/train-runs/{trainRunId}/seats?departureStationId=2&arrivalStationId=4`

- `departureStationId`, `arrivalStationId`: 승객이 타는 구간이에요. 열차 조회에서 고른 출발역·도착역을 그대로 보내 주세요.
- 좌석은 **구간 단위로 예약**돼요. 서울→대전으로 예약된 좌석도 대전→부산 구간은 다른 사람이 예약할 수 있어요.
- 구간을 보내지 않으면 운행 전체 구간 기준이에요. (어느 구간이든 예약돼 있으면 `reserved: true`)

**응답** `200`

```json
[
  { "seatId": 301, "carNo": 3, "seatNo": "1A", "seatClass": "일반실", "seatStatus": "AVAILABLE", "reserved": false },
  { "seatId": 302, "carNo": 3, "seatNo": "1B", "seatClass": "일반실", "seatStatus": "AVAILABLE", "reserved": true },
  { "seatId": 303, "carNo": 3, "seatNo": "1C", "seatClass": "일반실", "seatStatus": "BROKEN", "reserved": false }
]
```

- `seatStatus`: 좌석 자체 상태예요. `AVAILABLE`(정상) / `BROKEN`(고장) / `MAINTENANCE`(점검)
- `reserved`: 보낸 구간과 **겹치는 구간**으로 이미 예약된 좌석이면 `true`예요.
  - 예: 서울→대전 예약이 있으면 대전→부산 조회에서는 `false`, 서울→부산·대전→동대구 조회에서는 `true`
- `reserved: true`이거나 `seatStatus`가 `AVAILABLE`이 아닌 좌석은 선택할 수 없게 표시해주세요.

**에러**

| 상태 | code | 언제 |
| --- | --- | --- |
| 400 | `INVALID_INPUT` | 출발역·도착역 중 하나만 보냄, 운행이 서지 않는 역, 출발역이 도착역보다 뒤 |
| 404 | `TRAIN_RUN_NOT_FOUND` | 없는 운행 |

---

## 6. 예약하기

`POST /api/reservations`

**요청**

```json
{
  "memberId": 1,
  "trainRunId": 401,
  "departureStationId": 1,
  "arrivalStationId": 4,
  "passengers": [
    { "passengerName": "홍길동", "birthDate": "1995-03-10", "seatId": 301 },
    { "passengerName": "김철수", "birthDate": "1996-07-21", "seatId": 303 }
  ]
}
```

- 승객 수만큼 `passengers`에 넣어요. 승객 1명당 좌석 1개예요.
- 금액은 서버가 계산해요. 프론트는 보내지 않아요.

**응답** `201`

```json
{
  "reservationId": 5001,
  "reservationCode": "R20261217-0001",
  "reservationStatus": "예약대기",
  "totalAmount": 119600
}
```

- `reservationCode`: `R` + 예약한 날짜(`yyyyMMdd`) + `-` + 그날의 순번 4자리예요. 순번은 매일 `0001`부터 다시 시작해요.

**에러**

| 상태 | code | 언제 |
| --- | --- | --- |
| 400 | `INVALID_INPUT` | 승객이 없거나, 같은 좌석을 두 번 선택함 |
| 404 | `TRAIN_RUN_NOT_FOUND` | 없는 운행 |
| 409 | `SEAT_ALREADY_RESERVED` | 같은 좌석이 겹치는 구간으로 먼저 예약됨 → 좌석 목록을 다시 불러와 주세요 |
| 409 | `RESERVATION_CLOSED` | 열차 출발 10분 전 · 열차 출발 지남 (예약 마감) |

---

## 7. 결제하기

`POST /api/reservations/{reservationId}/payment`

실제 결제 연동 없이, 요청이 오면 결제 완료로 처리해요.

**요청**

```json
{ "memberId": 1, "paymentMethod": "카드" }
```

- `memberId`: 로그인한 회원 번호예요. 예약한 회원만 결제할 수 있어요.
- `paymentMethod`: `카드` / `계좌이체`
- 금액은 서버가 계산해요(예약할 때 확정된 금액). 프론트는 보내지 않아요.

**응답** `201`

```json
{
  "paymentId": 3001,
  "paymentAmount": 119600,
  "paymentStatus": "결제완료",
  "reservationStatus": "예약확정"
}
```

- 결제가 끝나면 승객별 승차권이 자동으로 발급돼요.

**에러**

| 상태 | code | 언제 |
| --- | --- | --- |
| 400 | `INVALID_INPUT` | `memberId`가 없거나, `paymentMethod`가 `카드`/`계좌이체`가 아님 |
| 404 | `RESERVATION_NOT_FOUND` | 없는 예약, 또는 다른 회원의 예약 |
| 409 | `ALREADY_PAID` | 이미 결제한 예약 |
| 409 | `RESERVATION_CANCELLED` | 취소된 예약 (직접 취소했거나, 결제 마감까지 결제하지 않아 자동 취소됨) |
| 409 | `RESERVATION_CLOSED` | 열차 출발 10분 전 · 열차 출발 지남 (결제 마감) |

---

## 8. 내 예약 목록

`GET /api/reservations?memberId=1`

**응답** `200`

```json
[
  {
    "reservationId": 5001,
    "reservationCode": "R20261217-0001",
    "reservationStatus": "예약확정",
    "trainNo": "KTX 001",
    "runDate": "2026-12-20",
    "departureStationName": "서울",
    "departureTime": "06:00",
    "arrivalStationName": "부산",
    "arrivalTime": "08:40",
    "passengerCount": 2,
    "totalAmount": 119600
  }
]
```

- 예약이 없으면 빈 배열 `[]`이에요.

---

## 9. 예약 상세

`GET /api/reservations/{reservationId}?memberId=1`

- `memberId`: 로그인한 회원 번호예요. 본인 예약만 볼 수 있어요.

**응답** `200`

```json
{
  "reservationId": 5001,
  "reservationCode": "R20261217-0001",
  "reservationStatus": "예약확정",
  "trainNo": "KTX 001",
  "runDate": "2026-12-20",
  "departureStationName": "서울",
  "departureTime": "06:00",
  "arrivalStationName": "부산",
  "arrivalTime": "08:40",
  "passengers": [
    { "passengerName": "홍길동", "carNo": 3, "seatNo": "1A", "seatClass": "일반실", "fareAmount": 59800, "ticketStatus": "발권" },
    { "passengerName": "김철수", "carNo": 3, "seatNo": "1C", "seatClass": "일반실", "fareAmount": 59800, "ticketStatus": "발권" }
  ],
  "payment": {
    "paymentMethod": "카드",
    "paymentAmount": 119600,
    "paymentStatus": "결제완료",
    "refundAmount": null,
    "refundedAt": null
  }
}
```

- 결제 전이면 `payment`는 `null`, `ticketStatus`도 `null`이에요.
- 결제한 예약을 취소했으면 `paymentStatus`는 `환불`, `refundAmount`(환불 금액)와 `refundedAt`(환불 일시, `2026-12-17 16:30`)이 들어가요. 환불 전이면 둘 다 `null`이에요.

**에러**

| 상태 | code | 언제 |
| --- | --- | --- |
| 400 | `INVALID_INPUT` | `memberId`가 없음 |
| 404 | `RESERVATION_NOT_FOUND` | 없는 예약, 또는 다른 회원의 예약 |

---

## 10. 예약 취소

`POST /api/reservations/{reservationId}/cancel`

**요청**

```json
{ "memberId": 1 }
```

- `memberId`: 로그인한 회원 번호예요. 예약한 회원만 취소할 수 있어요.

**응답** `200`

```json
{
  "reservationStatus": "예약취소",
  "refundAmount": 119600
}
```

- 결제 전에 취소하면 `refundAmount`는 `0`이에요.
- 결제한 예약은 결제 금액을 전액 환불해요. (열차 출발 전까지)
- 결제한 예약을 취소하면 결제는 `환불`, 승차권은 `취소`로 바뀌어요.
- 취소된 좌석은 다시 예약할 수 있어요.

**에러**

| 상태 | code | 언제 |
| --- | --- | --- |
| 400 | `INVALID_INPUT` | `memberId`가 없음 |
| 404 | `RESERVATION_NOT_FOUND` | 없는 예약, 또는 다른 회원의 예약 |
| 409 | `ALREADY_CANCELLED` | 이미 취소된 예약 |
| 409 | `ALREADY_DEPARTED` | 열차 출발 지남 |

---

## 11. 아이디 중복 확인

`GET /api/members/check?loginId=train01`

회원가입 화면의 "중복 확인" 버튼용이에요.

**응답** `200`

```json
{ "available": true }
```

- `available`: 사용할 수 있는 아이디면 `true`, 이미 있는 아이디면 `false`예요.
- 확인한 뒤 다른 사람이 먼저 가입할 수도 있어서, 회원가입(1번)에서도 다시 확인해요. 그때는 `409 DUPLICATE_LOGIN_ID`예요.

**에러**

| 상태 | code | 언제 |
| --- | --- | --- |
| 400 | `INVALID_INPUT` | `loginId`가 없거나 비어 있음 |

---

## 상태값

| 구분 | 값 |
| --- | --- |
| 예약 | 예약대기 → 예약확정 → 예약취소 |
| 결제 | 결제완료 → 환불 |
| 승차권 | 발권 → 취소 |
| 좌석 상태 (`seatStatus`) | `AVAILABLE`(정상) / `BROKEN`(고장) / `MAINTENANCE`(점검) |
