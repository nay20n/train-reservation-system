<script setup>
// 5. 좌석 조회 GET /api/train-runs/{trainRunId}/seats?departureStationId=&arrivalStationId=
//    (내 구간과 겹치게 예약된 좌석만 "예약됨" → 서울→대전 예약 좌석도 대전→부산은 고를 수 있다)
// 6. 예약하기 POST /api/reservations
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { api } from '@/api/client'
import { auth } from '@/auth'

const route = useRoute()
const router = useRouter()

const trainRunId = Number(route.params.trainRunId)

// 열차 조회 화면에서 넘겨준 정보
const q = route.query
const departureStationId = q.dep ? Number(q.dep) : null
const arrivalStationId = q.arr ? Number(q.arr) : null
const trip = {
  date: q.date ?? '',
  trainNo: q.trainNo ?? '',
  departureTime: q.departureTime ?? '',
  arrivalTime: q.arrivalTime ?? '',
}
// "일반실:59800,특실:83700" → { 일반실: 59800, 특실: 83700 } (예상 금액 표시용)
const fareByClass = Object.fromEntries(
  String(q.fares ?? '')
    .split(',')
    .filter(Boolean)
    .map((s) => {
      const [cls, amount] = s.split(':')
      return [cls, Number(amount)]
    }),
)
const missingTrip = !departureStationId || !arrivalStationId

const stationNames = ref({})

const seats = ref([])
const loading = ref(true)
const loadError = ref('')

const selectedCar = ref(null)
// 고른 좌석: 고른 순서대로 { seat, passengerName, birthDate }
const selections = ref([])

const errorMessage = ref('')
const submitting = ref(false)

// 생년월일 최대값: 오늘 (내 컴퓨터 시간 기준)
const now = new Date()
const today = `${now.getFullYear()}-${String(now.getMonth() + 1).padStart(2, '0')}-${String(now.getDate()).padStart(2, '0')}`

// ---------- 좌석 불러오기 ----------
async function loadSeats() {
  loading.value = true
  loadError.value = ''
  try {
    seats.value = await api.get(`/api/train-runs/${trainRunId}/seats`, { departureStationId, arrivalStationId })
    if (selectedCar.value == null) {
      // 열차 조회에서 고른 등급의 첫 호차를 먼저 보여준다
      const first = seats.value.find((s) => s.seatClass === q.seatClass) ?? seats.value[0]
      selectedCar.value = first?.carNo ?? null
    }
  } catch (e) {
    loadError.value = e.code === 'TRAIN_RUN_NOT_FOUND' ? '없는 운행이에요. 열차를 다시 조회해 주세요.' : e.message
  } finally {
    loading.value = false
  }
}

onMounted(async () => {
  if (missingTrip) {
    loading.value = false
    return
  }
  loadSeats()
  try {
    const stations = await api.get('/api/stations')
    stationNames.value = Object.fromEntries(stations.map((s) => [s.stationId, s.stationName]))
  } catch {
    // 역 이름은 보여주기용이라 실패해도 계속 진행
  }
})

// ---------- 호차·좌석 배치 ----------
const cars = computed(() => {
  const map = new Map()
  for (const s of seats.value) {
    if (!map.has(s.carNo)) map.set(s.carNo, { carNo: s.carNo, seatClass: s.seatClass, left: 0 })
    if (isSelectable(s)) map.get(s.carNo).left++
  }
  return [...map.values()].sort((a, b) => a.carNo - b.carNo)
})

const parseSeatNo = (seatNo) => {
  const m = /^(\d+)([A-Z])$/.exec(seatNo)
  return m ? { row: Number(m[1]), col: m[2] } : { row: 0, col: seatNo }
}

// 선택한 호차의 좌석을 줄 단위로: 가운데 통로를 두고 왼쪽·오른쪽으로 나눈다
const seatLayout = computed(() => {
  const carSeats = seats.value.filter((s) => s.carNo === selectedCar.value)
  const cols = [...new Set(carSeats.map((s) => parseSeatNo(s.seatNo).col))].sort()
  const rows = [...new Set(carSeats.map((s) => parseSeatNo(s.seatNo).row))].sort((a, b) => a - b)
  const bySeatNo = Object.fromEntries(carSeats.map((s) => [s.seatNo, s]))
  const split = Math.floor(cols.length / 2) // 3열이면 A | B C, 4열이면 A B | C D
  return {
    leftCols: cols.slice(0, split),
    rightCols: cols.slice(split),
    rows: rows.map((row) => ({
      row,
      left: cols.slice(0, split).map((c) => bySeatNo[`${row}${c}`] ?? null),
      right: cols.slice(split).map((c) => bySeatNo[`${row}${c}`] ?? null),
    })),
  }
})

const isSelectable = (seat) => seat.seatStatus === 'AVAILABLE' && !seat.reserved
const isSelected = (seat) => selections.value.some((s) => s.seat.seatId === seat.seatId)

function seatState(seat) {
  if (isSelected(seat)) return 'selected'
  if (seat.reserved) return 'reserved'
  if (seat.seatStatus !== 'AVAILABLE') return 'unavailable'
  return 'available'
}

function seatTitle(seat) {
  const base = `${seat.carNo}호차 ${seat.seatNo} (${seat.seatClass})`
  if (seat.reserved) return `${base} · 이미 예약됨`
  if (seat.seatStatus === 'BROKEN') return `${base} · 고장`
  if (seat.seatStatus === 'MAINTENANCE') return `${base} · 점검 중`
  return base
}

function toggleSeat(seat) {
  if (!isSelectable(seat)) return
  errorMessage.value = ''
  const idx = selections.value.findIndex((s) => s.seat.seatId === seat.seatId)
  if (idx >= 0) {
    selections.value.splice(idx, 1)
  } else {
    // 첫 번째 승객 이름은 로그인한 회원 이름으로 채워 둔다
    const name = selections.value.length === 0 ? (auth.name ?? '') : ''
    selections.value.push({ seat, passengerName: name, birthDate: '' })
  }
}

// ---------- 금액 ----------
const won = (amount) => `${Number(amount).toLocaleString('ko-KR')}원`
const fareOf = (seat) => fareByClass[seat.seatClass]
const estimatedTotal = computed(() => {
  if (selections.value.length === 0) return null
  const amounts = selections.value.map((s) => fareOf(s.seat))
  return amounts.every((a) => typeof a === 'number' && !Number.isNaN(a)) ? amounts.reduce((a, b) => a + b, 0) : null
})

// ---------- 화면 위쪽 요약 ----------
const WEEKDAYS = ['일', '월', '화', '수', '목', '금', '토']
const tripDate = computed(() => {
  if (!trip.date) return ''
  const [y, m, d] = trip.date.split('-').map(Number)
  return `${m}월 ${d}일 (${WEEKDAYS[new Date(y, m - 1, d).getDay()]})`
})

// ---------- 예약하기 ----------
function validate() {
  if (selections.value.length === 0) return '좌석을 골라 주세요.'
  if (selections.value.some((s) => !s.passengerName.trim())) return '승객 이름을 모두 입력해 주세요.'
  return ''
}

async function reserve() {
  errorMessage.value = validate()
  if (errorMessage.value) return

  submitting.value = true
  try {
    const result = await api.post('/api/reservations', {
      memberId: auth.memberId,
      trainRunId,
      departureStationId,
      arrivalStationId,
      passengers: selections.value.map((s) => ({
        passengerName: s.passengerName.trim(),
        birthDate: s.birthDate || null, // 선택값
        seatId: s.seat.seatId,
      })),
    })
    router.push({ name: 'reservation-detail', params: { reservationId: result.reservationId }, query: { reserved: '1' } })
  } catch (e) {
    if (e.code === 'SEAT_ALREADY_RESERVED') {
      // 다른 사람이 먼저 예약한 좌석: 좌석을 다시 불러오고, 이제 고를 수 없는 좌석은 선택에서 뺀다
      await loadSeats()
      const selectable = new Set(seats.value.filter(isSelectable).map((s) => s.seatId))
      selections.value = selections.value.filter((s) => selectable.has(s.seat.seatId))
      errorMessage.value = '다른 분이 먼저 예약한 좌석이 있어요. 좌석을 다시 골라 주세요.'
    } else if (e.code === 'RESERVATION_CLOSED') {
      errorMessage.value = '예약이 마감된 열차예요. (출발 10분 전까지만 예약할 수 있어요)'
    } else {
      errorMessage.value = e.message
    }
  } finally {
    submitting.value = false
  }
}

function backToSearch() {
  router.push({ name: 'train-search', query: q.dep ? { dep: q.dep, arr: q.arr, date: q.date } : {} })
}
</script>

<template>
  <div class="page">
    <!-- 열차 조회를 거치지 않고 들어온 경우 -->
    <section v-if="missingTrip" class="card notice">
      <p class="notice-title">열차 정보가 없어요.</p>
      <p class="notice-desc">열차 조회 화면에서 열차와 좌석 등급을 먼저 골라 주세요.</p>
      <button type="button" class="btn btn-primary" @click="backToSearch">열차 조회로 가기</button>
    </section>

    <template v-else>
      <!-- 여정 요약 -->
      <section class="trip card">
        <button type="button" class="btn btn-ghost back" @click="backToSearch">← 다른 열차</button>
        <div class="trip-main">
          <span class="badge">{{ trip.trainNo || `운행 ${trainRunId}` }}</span>
          <span class="trip-date">{{ tripDate }}</span>
        </div>
        <div class="trip-route">
          <span>
            <strong>{{ trip.departureTime }}</strong> {{ stationNames[departureStationId] }}
          </span>
          <span class="arrow">→</span>
          <span>
            <strong>{{ trip.arrivalTime }}</strong> {{ stationNames[arrivalStationId] }}
          </span>
        </div>
      </section>

      <div v-if="loading" class="card notice"><p class="notice-desc">좌석을 불러오는 중이에요…</p></div>

      <section v-else-if="loadError" class="card notice">
        <p class="notice-title">좌석을 불러오지 못했어요.</p>
        <p class="notice-desc">{{ loadError }}</p>
        <button type="button" class="btn btn-primary" @click="backToSearch">열차 조회로 가기</button>
      </section>

      <div v-else class="layout">
        <!-- 좌석 배치도 -->
        <section class="card seat-card">
          <div class="car-tabs" role="tablist">
            <button
              v-for="car in cars"
              :key="car.carNo"
              type="button"
              role="tab"
              class="car-tab"
              :class="{ active: car.carNo === selectedCar }"
              :aria-selected="car.carNo === selectedCar"
              @click="selectedCar = car.carNo"
            >
              <span class="car-no">{{ car.carNo }}호차</span>
              <span class="car-meta">{{ car.seatClass }} · 잔여 {{ car.left }}석</span>
            </button>
          </div>

          <ul class="legend">
            <li><i class="dot available"></i>선택 가능</li>
            <li><i class="dot selected"></i>선택함</li>
            <li><i class="dot reserved"></i>예약됨</li>
            <li><i class="dot unavailable"></i>고장·점검</li>
          </ul>

          <div class="coach">
            <div class="coach-front">진행 방향 ▲</div>
            <div class="seat-head">
              <span v-for="c in seatLayout.leftCols" :key="c">{{ c }}</span>
              <span class="aisle"></span>
              <span v-for="c in seatLayout.rightCols" :key="c">{{ c }}</span>
            </div>
            <div v-for="r in seatLayout.rows" :key="r.row" class="seat-row">
              <template v-for="(seat, i) in r.left" :key="`l${i}`">
                <button
                  v-if="seat"
                  type="button"
                  class="seat"
                  :class="seatState(seat)"
                  :disabled="!isSelectable(seat)"
                  :title="seatTitle(seat)"
                  :aria-label="seatTitle(seat)"
                  :aria-pressed="isSelected(seat)"
                  @click="toggleSeat(seat)"
                >
                  {{ seat.seatNo }}
                </button>
                <span v-else class="seat empty"></span>
              </template>
              <span class="aisle">{{ r.row }}</span>
              <template v-for="(seat, i) in r.right" :key="`r${i}`">
                <button
                  v-if="seat"
                  type="button"
                  class="seat"
                  :class="seatState(seat)"
                  :disabled="!isSelectable(seat)"
                  :title="seatTitle(seat)"
                  :aria-label="seatTitle(seat)"
                  :aria-pressed="isSelected(seat)"
                  @click="toggleSeat(seat)"
                >
                  {{ seat.seatNo }}
                </button>
                <span v-else class="seat empty"></span>
              </template>
            </div>
          </div>
        </section>

        <!-- 선택한 좌석과 승객 정보 -->
        <aside class="card summary">
          <h3 class="summary-title">
            승객 정보 <span class="count">{{ selections.length }}명</span>
          </h3>

          <p v-if="selections.length === 0" class="summary-empty">
            왼쪽 배치도에서 좌석을 골라 주세요.<br />승객 1명당 좌석 1개예요.
          </p>

          <ol v-else class="passengers">
            <li v-for="(s, i) in selections" :key="s.seat.seatId" class="passenger">
              <div class="passenger-head">
                <span class="passenger-seat">
                  {{ s.seat.carNo }}호차 {{ s.seat.seatNo }}
                  <span class="seat-class" :class="{ premium: s.seat.seatClass === '특실' }">{{ s.seat.seatClass }}</span>
                </span>
                <span class="passenger-fare">{{ fareOf(s.seat) != null ? won(fareOf(s.seat)) : '' }}</span>
                <button type="button" class="remove" :aria-label="`${s.seat.seatNo} 선택 취소`" @click="toggleSeat(s.seat)">
                  ✕
                </button>
              </div>
              <div class="passenger-fields">
                <input
                  v-model="s.passengerName"
                  class="input"
                  maxlength="50"
                  :placeholder="`승객 ${i + 1} 이름`"
                  :aria-label="`승객 ${i + 1} 이름`"
                />
                <input
                  v-model="s.birthDate"
                  class="input"
                  type="date"
                  :max="today"
                  :aria-label="`승객 ${i + 1} 생년월일 (선택)`"
                  title="생년월일 (선택)"
                />
              </div>
            </li>
          </ol>

          <div class="total">
            <span>예상 금액</span>
            <strong>{{ estimatedTotal != null ? won(estimatedTotal) : '-' }}</strong>
          </div>
          <p class="total-note">최종 금액은 예약할 때 확정돼요. 생년월일은 선택 입력이에요.</p>

          <p v-if="errorMessage" class="alert alert-error">{{ errorMessage }}</p>
          <button
            type="button"
            class="btn btn-primary btn-block"
            :disabled="submitting || selections.length === 0"
            @click="reserve"
          >
            {{ submitting ? '예약하는 중…' : selections.length ? `${selections.length}석 예약하기` : '좌석을 골라 주세요' }}
          </button>
        </aside>
      </div>
    </template>
  </div>
</template>

<style scoped>
.page {
  max-width: 1040px;
  margin: 0 auto;
  display: flex;
  flex-direction: column;
  gap: 20px;
}

/* ---------- 안내 카드 ---------- */
.notice {
  text-align: center;
  padding: 48px 24px;
}
.notice-title {
  margin: 0 0 6px;
  font-weight: 600;
}
.notice-desc {
  margin: 0 0 20px;
  color: var(--color-text-sub);
}
.notice-desc:last-child {
  margin-bottom: 0;
}

/* ---------- 여정 요약 ---------- */
.trip {
  display: flex;
  align-items: center;
  gap: 20px;
  padding: 18px 24px;
  flex-wrap: wrap;
}
.trip-main {
  display: flex;
  align-items: center;
  gap: 10px;
}
.badge {
  padding: 3px 10px;
  border-radius: 6px;
  background: var(--color-primary-soft);
  color: var(--color-primary);
  font-size: 0.85rem;
  font-weight: 700;
}
.trip-date {
  font-weight: 600;
}
.trip-route {
  display: flex;
  align-items: center;
  gap: 10px;
  color: var(--color-text-sub);
}
.trip-route strong {
  color: var(--color-text);
  font-size: 1.1rem;
}
.arrow {
  color: var(--color-text-muted);
}

/* ---------- 2단 배치 ---------- */
.layout {
  display: grid;
  grid-template-columns: 1fr 360px;
  gap: 20px;
  align-items: start;
}
.layout > * {
  min-width: 0; /* 호차 탭이 많아도 화면 밖으로 넘치지 않게 (탭 영역만 가로 스크롤) */
}

/* ---------- 호차 탭 ---------- */
.seat-card {
  padding: 24px;
}
.car-tabs {
  display: flex;
  gap: 8px;
  overflow-x: auto;
  padding-bottom: 2px;
}
.car-tab {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  gap: 2px;
  min-width: 120px;
  padding: 10px 14px;
  font: inherit;
  text-align: left;
  border: 1px solid var(--color-border);
  border-radius: var(--radius);
  background: var(--color-surface);
  cursor: pointer;
  transition: border-color 0.15s, background 0.15s;
}
.car-tab:hover {
  border-color: var(--color-primary);
}
.car-tab.active {
  border-color: var(--color-primary);
  background: var(--color-primary-soft);
}
.car-no {
  font-weight: 700;
}
.car-tab.active .car-no {
  color: var(--color-primary);
}
.car-meta {
  font-size: 0.8rem;
  color: var(--color-text-sub);
}

/* ---------- 범례 ---------- */
.legend {
  display: flex;
  flex-wrap: wrap;
  gap: 16px;
  margin: 18px 0;
  padding: 0;
  list-style: none;
  font-size: 0.85rem;
  color: var(--color-text-sub);
}
.legend li {
  display: flex;
  align-items: center;
  gap: 6px;
}
.dot {
  width: 14px;
  height: 14px;
  border-radius: 4px;
  border: 1px solid var(--color-border);
}

/* ---------- 객차 배치도 ---------- */
.coach {
  --seat: 46px;
  width: fit-content;
  margin: 0 auto;
  padding: 16px 20px 20px;
  border: 2px solid var(--color-border);
  border-radius: 28px 28px 14px 14px;
  background: #fafbfd;
}
.coach-front {
  margin-bottom: 12px;
  text-align: center;
  font-size: 0.78rem;
  color: var(--color-text-muted);
}
.seat-head,
.seat-row {
  display: flex;
  gap: 8px;
  justify-content: center;
}
.seat-head {
  margin-bottom: 6px;
}
.seat-head span {
  width: var(--seat);
  text-align: center;
  font-size: 0.78rem;
  font-weight: 600;
  color: var(--color-text-muted);
}
.seat-row + .seat-row {
  margin-top: 8px;
}
.aisle {
  display: grid;
  place-items: center;
  width: 28px !important;
  font-size: 0.75rem;
  color: var(--color-text-muted);
}

.seat {
  width: var(--seat);
  height: var(--seat);
  font: inherit;
  font-size: 0.82rem;
  font-weight: 600;
  border-radius: 10px 10px 6px 6px;
  border: 1px solid var(--color-border);
  transition: background 0.12s, border-color 0.12s, color 0.12s, transform 0.12s;
}
.seat.empty {
  visibility: hidden;
}
.seat.available,
.dot.available {
  background: var(--color-surface);
  color: var(--color-text);
}
.seat.available {
  cursor: pointer;
}
.seat.available:hover {
  border-color: var(--color-primary);
  color: var(--color-primary);
  transform: translateY(-1px);
}
.seat.selected,
.dot.selected {
  background: var(--color-primary);
  border-color: var(--color-primary);
  color: #fff;
}
.seat.selected {
  cursor: pointer;
}
.seat.reserved,
.dot.reserved {
  background: #e4e8ef;
  border-color: #e4e8ef;
  color: #a3abba;
}
.seat.unavailable,
.dot.unavailable {
  background: repeating-linear-gradient(45deg, #f3f4f6, #f3f4f6 4px, #e5e7eb 4px, #e5e7eb 8px);
  color: #b0b7c3;
}
.seat:disabled {
  cursor: not-allowed;
}
.seat:focus-visible {
  outline: none;
  box-shadow: var(--focus-ring);
}

/* ---------- 승객 정보 ---------- */
.summary {
  position: sticky;
  top: 88px;
  padding: 24px;
  display: flex;
  flex-direction: column;
  gap: 14px;
}
.summary-title {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 1.1rem;
}
.count {
  padding: 1px 8px;
  border-radius: 999px;
  background: var(--color-bg);
  font-size: 0.85rem;
  color: var(--color-text-sub);
}
.summary-empty {
  margin: 0;
  padding: 24px 12px;
  text-align: center;
  border: 1px dashed var(--color-border);
  border-radius: var(--radius);
  color: var(--color-text-sub);
  font-size: 0.92rem;
}
.passengers {
  list-style: none;
  margin: 0;
  padding: 0;
  display: flex;
  flex-direction: column;
  gap: 12px;
  max-height: 46vh;
  overflow-y: auto;
}
.passenger {
  padding: 12px;
  border: 1px solid var(--color-border);
  border-radius: var(--radius);
}
.passenger-head {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 10px;
}
.passenger-seat {
  flex: 1;
  font-weight: 600;
}
.seat-class {
  margin-left: 4px;
  font-size: 0.8rem;
  font-weight: 500;
  color: var(--color-text-sub);
}
.seat-class.premium {
  color: #9a6b00;
}
.passenger-fare {
  font-size: 0.9rem;
  color: var(--color-text-sub);
}
.remove {
  width: 26px;
  height: 26px;
  border: none;
  border-radius: 50%;
  background: transparent;
  color: var(--color-text-muted);
  cursor: pointer;
}
.remove:hover {
  background: var(--color-danger-soft);
  color: var(--color-danger);
}
.passenger-fields {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 8px;
}
.passenger-fields .input {
  height: 40px;
  min-width: 0;
  padding: 0 10px;
  font-size: 0.92rem;
}

.total {
  display: flex;
  justify-content: space-between;
  align-items: baseline;
  padding-top: 14px;
  border-top: 1px solid var(--color-border);
}
.total strong {
  font-size: 1.4rem;
  color: var(--color-primary);
}
.total-note {
  margin: -8px 0 0;
  font-size: 0.8rem;
  color: var(--color-text-muted);
}

/* ---------- 좁은 화면 ---------- */
@media (max-width: 880px) {
  .layout {
    grid-template-columns: 1fr;
  }
  .summary {
    position: static;
  }
  .passengers {
    max-height: none;
  }
}
@media (max-width: 480px) {
  .trip,
  .seat-card,
  .summary {
    padding: 16px;
  }
  .coach {
    --seat: 40px;
    padding: 12px;
  }
  .seat-head,
  .seat-row {
    gap: 6px;
  }
  .aisle {
    width: 20px !important;
  }
}
</style>
