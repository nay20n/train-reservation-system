<script setup>
// 3. 역 목록 GET /api/stations
// 4. 열차 조회 GET /api/train-runs?departureStationId=&arrivalStationId=&date=
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { api } from '@/api/client'

const route = useRoute()
const router = useRouter()

// 오늘 날짜 (yyyy-MM-dd, 내 컴퓨터 시간 기준)
function todayString() {
  const d = new Date()
  const pad = (n) => String(n).padStart(2, '0')
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}`
}
const today = todayString()

const stations = ref([])
const stationError = ref('')

// 조회 조건은 주소(?dep=1&arr=4&date=...)에도 남겨서, 좌석 화면에서 뒤로 오면 결과가 그대로 보이게 한다
const form = reactive({
  departureStationId: route.query.dep ? Number(route.query.dep) : null,
  arrivalStationId: route.query.arr ? Number(route.query.arr) : null,
  date: route.query.date || today,
})

const trainRuns = ref([])
const searched = ref(false) // 한 번이라도 조회했는지 (빈 결과 안내용)
const searching = ref(false)
const errorMessage = ref('')

const stationName = (id) => stations.value.find((s) => s.stationId === id)?.stationName ?? ''

const searchedCondition = ref(null) // 결과 위에 보여줄 "서울 → 부산 · 12월 20일 (일)"

onMounted(async () => {
  try {
    stations.value = await api.get('/api/stations')
  } catch (e) {
    stationError.value = e.message
    return
  }
  // 처음 들어오면 서울 → 부산을 기본으로 골라 둔다
  if (form.departureStationId == null && stations.value.length > 0) {
    form.departureStationId = stations.value[0].stationId
  }
  if (form.arrivalStationId == null && stations.value.length > 1) {
    form.arrivalStationId = stations.value[stations.value.length - 1].stationId
  }
  if (route.query.dep && route.query.arr && route.query.date) {
    search()
  }
})

function swapStations() {
  ;[form.departureStationId, form.arrivalStationId] = [form.arrivalStationId, form.departureStationId]
}

async function search() {
  errorMessage.value = ''
  if (!form.departureStationId || !form.arrivalStationId || !form.date) {
    errorMessage.value = '출발역, 도착역, 날짜를 모두 골라 주세요.'
    return
  }
  if (form.departureStationId === form.arrivalStationId) {
    errorMessage.value = '출발역과 도착역이 같아요.'
    return
  }

  router.replace({ query: { dep: form.departureStationId, arr: form.arrivalStationId, date: form.date } })

  searching.value = true
  try {
    trainRuns.value = await api.get('/api/train-runs', {
      departureStationId: form.departureStationId,
      arrivalStationId: form.arrivalStationId,
      date: form.date,
    })
    searched.value = true
    searchedCondition.value = {
      departureStationId: form.departureStationId,
      arrivalStationId: form.arrivalStationId,
      date: form.date,
    }
  } catch (e) {
    trainRuns.value = []
    searched.value = false
    errorMessage.value = e.message
  } finally {
    searching.value = false
  }
}

// "06:00" → 분
const toMinutes = (hhmm) => {
  const [h, m] = hhmm.split(':').map(Number)
  return h * 60 + m
}
function duration(dep, arr) {
  let diff = toMinutes(arr) - toMinutes(dep)
  if (diff < 0) diff += 24 * 60 // 자정을 넘기는 열차
  const h = Math.floor(diff / 60)
  const m = diff % 60
  return h > 0 ? `${h}시간 ${m > 0 ? `${m}분` : ''}`.trim() : `${m}분`
}

const won = (amount) => `${Number(amount).toLocaleString('ko-KR')}원`

const WEEKDAYS = ['일', '월', '화', '수', '목', '금', '토']
function formatDate(yyyyMMdd) {
  const [y, m, d] = yyyyMMdd.split('-').map(Number)
  const date = new Date(y, m - 1, d)
  return `${m}월 ${d}일 (${WEEKDAYS[date.getDay()]})`
}

const resultTitle = computed(() => {
  const c = searchedCondition.value
  if (!c) return ''
  return `${stationName(c.departureStationId)} → ${stationName(c.arrivalStationId)}`
})

// 좌석 선택 화면으로: 예약하기(6번)에 필요한 출발역·도착역과 화면에 보여줄 정보를 함께 넘긴다
function selectFare(run, fare) {
  const c = searchedCondition.value
  router.push({
    name: 'seat-select',
    params: { trainRunId: run.trainRunId },
    query: {
      dep: c.departureStationId,
      arr: c.arrivalStationId,
      date: c.date,
      seatClass: fare.seatClass,
      trainNo: run.trainNo,
      departureTime: run.departureTime,
      arrivalTime: run.arrivalTime,
      // 좌석 화면에서 예상 금액을 보여주려고 등급별 운임을 넘긴다 (실제 금액은 서버가 계산)
      fares: run.fares.map((f) => `${f.seatClass}:${f.fareAmount}`).join(','),
    },
  })
}
</script>

<template>
  <div class="page">
    <section class="card search-card">
      <h2 class="card-title">열차 조회</h2>
      <p class="card-subtitle">출발역과 도착역, 날짜를 고르고 열차를 찾아보세요.</p>

      <p v-if="stationError" class="alert alert-error">역 목록을 불러오지 못했어요. {{ stationError }}</p>

      <form class="search-form" @submit.prevent="search" novalidate>
        <div class="stations">
          <div class="field">
            <label class="field-label" for="dep">출발역</label>
            <select id="dep" v-model="form.departureStationId" class="input">
              <option v-for="s in stations" :key="s.stationId" :value="s.stationId">{{ s.stationName }}</option>
            </select>
          </div>

          <button type="button" class="swap" title="출발역과 도착역 바꾸기" aria-label="출발역과 도착역 바꾸기" @click="swapStations">
            <svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
              <path d="M7 4 3 8l4 4M3 8h14M17 20l4-4-4-4M21 16H7" />
            </svg>
          </button>

          <div class="field">
            <label class="field-label" for="arr">도착역</label>
            <select id="arr" v-model="form.arrivalStationId" class="input">
              <option v-for="s in stations" :key="s.stationId" :value="s.stationId">{{ s.stationName }}</option>
            </select>
          </div>
        </div>

        <div class="field date-field">
          <label class="field-label" for="date">출발일</label>
          <input id="date" v-model="form.date" class="input" type="date" :min="today" />
        </div>

        <button type="submit" class="btn btn-primary search-btn" :disabled="searching || !stations.length">
          {{ searching ? '조회 중…' : '열차 조회' }}
        </button>
      </form>

      <p v-if="errorMessage" class="alert alert-error form-error">{{ errorMessage }}</p>
    </section>

    <section v-if="searched" class="results">
      <div class="results-head">
        <h3>{{ resultTitle }}</h3>
        <span class="results-meta">{{ formatDate(searchedCondition.date) }} · {{ trainRuns.length }}건</span>
      </div>

      <div v-if="trainRuns.length === 0" class="card empty">
        <p class="empty-title">예약할 수 있는 열차가 없어요.</p>
        <p class="empty-desc">다른 날짜나 구간으로 다시 조회해 보세요. 출발 10분 전이 지난 열차는 목록에 나오지 않아요.</p>
      </div>

      <ul v-else class="run-list">
        <li v-for="run in trainRuns" :key="run.trainRunId" class="card run">
          <div class="run-info">
            <div class="run-train">
              <span class="badge">{{ run.trainType }}</span>
              <span class="train-no">{{ run.trainNo }}</span>
            </div>
            <div class="run-times">
              <div class="time-block">
                <strong>{{ run.departureTime }}</strong>
                <span>{{ stationName(searchedCondition.departureStationId) }}</span>
              </div>
              <div class="time-line">
                <span>{{ duration(run.departureTime, run.arrivalTime) }}</span>
              </div>
              <div class="time-block">
                <strong>{{ run.arrivalTime }}</strong>
                <span>{{ stationName(searchedCondition.arrivalStationId) }}</span>
              </div>
            </div>
          </div>

          <div class="fares">
            <button
              v-for="fare in run.fares"
              :key="fare.seatClass"
              type="button"
              class="fare"
              :class="{ premium: fare.seatClass === '특실' }"
              @click="selectFare(run, fare)"
            >
              <span class="fare-class">{{ fare.seatClass }}</span>
              <span class="fare-amount">{{ won(fare.fareAmount) }}</span>
            </button>
          </div>
        </li>
      </ul>
    </section>
  </div>
</template>

<style scoped>
.page {
  max-width: 880px;
  margin: 0 auto;
  display: flex;
  flex-direction: column;
  gap: 28px;
}

/* ---------- 조회 조건 ---------- */
.search-card .card-subtitle {
  margin-bottom: 24px;
}
.search-form {
  display: grid;
  grid-template-columns: 1fr 200px auto;
  gap: 14px;
  align-items: end;
}
.stations {
  display: grid;
  grid-template-columns: 1fr auto 1fr;
  gap: 8px;
  align-items: end;
}
select.input {
  appearance: none;
  padding-right: 36px;
  background-image: url("data:image/svg+xml,%3Csvg xmlns='http://www.w3.org/2000/svg' width='12' height='12' viewBox='0 0 24 24' fill='none' stroke='%235b6577' stroke-width='2.5' stroke-linecap='round' stroke-linejoin='round'%3E%3Cpath d='m6 9 6 6 6-6'/%3E%3C/svg%3E");
  background-repeat: no-repeat;
  background-position: right 14px center;
  cursor: pointer;
}
.swap {
  display: grid;
  place-items: center;
  width: 40px;
  height: 40px;
  margin-bottom: 3px;
  border: 1px solid var(--color-border);
  border-radius: 50%;
  background: var(--color-surface);
  color: var(--color-text-sub);
  cursor: pointer;
  transition: background 0.15s, color 0.15s, transform 0.2s;
}
.swap:hover {
  background: var(--color-primary-soft);
  color: var(--color-primary);
  transform: rotate(180deg);
}
.search-btn {
  padding: 0 24px;
}
.form-error {
  margin-top: 16px;
}

/* ---------- 결과 ---------- */
.results-head {
  display: flex;
  align-items: baseline;
  gap: 12px;
  margin: 0 4px 14px;
}
.results-head h3 {
  font-size: 1.25rem;
}
.results-meta {
  color: var(--color-text-sub);
}

.empty {
  text-align: center;
  padding: 48px 24px;
}
.empty-title {
  margin: 0 0 6px;
  font-weight: 600;
}
.empty-desc {
  margin: 0;
  color: var(--color-text-sub);
  font-size: 0.92rem;
}

.run-list {
  list-style: none;
  margin: 0;
  padding: 0;
  display: flex;
  flex-direction: column;
  gap: 12px;
}
.run {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 24px;
  padding: 22px 24px;
}
.run-info {
  display: flex;
  flex-direction: column;
  gap: 12px;
  flex: 1;
  min-width: 0;
}
.run-train {
  display: flex;
  align-items: center;
  gap: 8px;
}
.badge {
  padding: 2px 8px;
  border-radius: 6px;
  background: var(--color-primary-soft);
  color: var(--color-primary);
  font-size: 0.78rem;
  font-weight: 700;
}
.train-no {
  font-weight: 600;
  color: var(--color-text-sub);
}
.run-times {
  display: flex;
  align-items: center;
  gap: 16px;
}
.time-block {
  display: flex;
  flex-direction: column;
}
.time-block strong {
  font-size: 1.5rem;
  font-weight: 700;
  letter-spacing: -0.02em;
  line-height: 1.2;
}
.time-block span {
  font-size: 0.88rem;
  color: var(--color-text-sub);
}
.time-line {
  position: relative;
  flex: 0 1 140px;
  min-width: 70px;
  text-align: center;
  font-size: 0.82rem;
  color: var(--color-text-muted);
}
.time-line::before {
  content: '';
  position: absolute;
  left: 0;
  right: 0;
  top: 50%;
  border-top: 1px dashed var(--color-border);
}
.time-line span {
  position: relative;
  padding: 0 8px;
  background: var(--color-surface);
}

.fares {
  display: flex;
  gap: 10px;
}
.fare {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 2px;
  min-width: 112px;
  padding: 12px 14px;
  font: inherit;
  border: 1px solid var(--color-border);
  border-radius: var(--radius);
  background: var(--color-surface);
  cursor: pointer;
  transition: border-color 0.15s, background 0.15s, box-shadow 0.15s;
}
.fare:hover {
  border-color: var(--color-primary);
  background: var(--color-primary-soft);
}
.fare:focus-visible {
  outline: none;
  box-shadow: var(--focus-ring);
}
.fare-class {
  font-size: 0.85rem;
  color: var(--color-text-sub);
}
.fare-amount {
  font-weight: 700;
  color: var(--color-primary);
}
.fare.premium .fare-class {
  color: #9a6b00;
}

/* ---------- 좁은 화면 ---------- */
@media (max-width: 760px) {
  .search-form {
    grid-template-columns: 1fr;
  }
  .search-btn {
    width: 100%;
  }
  .run {
    flex-direction: column;
    align-items: stretch;
  }
  .fares .fare {
    flex: 1;
    min-width: 0;
  }
}
@media (max-width: 480px) {
  .card.search-card {
    padding: 28px 20px;
  }
  .run {
    padding: 18px;
  }
}
</style>
