<script setup>
// 8. 내 예약 목록 GET /api/reservations?memberId=
import { computed, onMounted, ref } from 'vue'
import { api } from '@/api/client'
import { auth } from '@/auth'
import { chipClass, won } from '@/utils/format'

const reservations = ref([]) // 서버가 최근 예약한 순서로 준다
const loading = ref(true)
const loadError = ref('')

const FILTERS = [
  { key: 'all', label: '전체' },
  { key: '예약대기', label: '결제 대기' },
  { key: '예약확정', label: '예약확정' },
  { key: '예약취소', label: '취소' },
]
const filter = ref('all')

async function load() {
  loading.value = true
  loadError.value = ''
  try {
    reservations.value = await api.get('/api/reservations', { memberId: auth.memberId })
  } catch (e) {
    loadError.value = e.message
  } finally {
    loading.value = false
  }
}
onMounted(load)

const countOf = (key) =>
  key === 'all' ? reservations.value.length : reservations.value.filter((r) => r.reservationStatus === key).length

const filtered = computed(() =>
  filter.value === 'all' ? reservations.value : reservations.value.filter((r) => r.reservationStatus === filter.value),
)

const waitingCount = computed(() => countOf('예약대기'))

// 출발 일시가 지났는지 (내 컴퓨터 시간 기준, 표시용)
function isPast(r) {
  const [y, m, d] = r.runDate.split('-').map(Number)
  const [hh, mm] = r.departureTime.split(':').map(Number)
  return new Date(y, m - 1, d, hh, mm) < new Date()
}

const WEEKDAYS = ['일', '월', '화', '수', '목', '금', '토']
function dateParts(yyyyMMdd) {
  const [y, m, d] = yyyyMMdd.split('-').map(Number)
  return { month: m, day: d, weekday: WEEKDAYS[new Date(y, m - 1, d).getDay()] }
}

const emptyMessage = computed(() => {
  if (filter.value === '예약대기') return '결제를 기다리는 예약이 없어요.'
  if (filter.value === '예약확정') return '확정된 예약이 없어요.'
  if (filter.value === '예약취소') return '취소한 예약이 없어요.'
  return '아직 예약한 열차가 없어요.'
})
</script>

<template>
  <div class="page">
    <div class="page-head">
      <div>
        <h2 class="title">내 예약</h2>
        <p class="subtitle">최근에 예약한 순서로 보여드려요.</p>
      </div>
      <RouterLink to="/trains" class="btn btn-primary new-btn">+ 새 예약</RouterLink>
    </div>

    <p v-if="!loading && waitingCount > 0" class="alert waiting-alert">
      결제를 기다리는 예약이 <strong>{{ waitingCount }}건</strong> 있어요. 출발 10분 전까지 결제하지 않으면 자동으로 취소돼요.
    </p>

    <div class="tabs" role="tablist">
      <button
        v-for="f in FILTERS"
        :key="f.key"
        type="button"
        role="tab"
        class="tab"
        :class="{ active: filter === f.key }"
        :aria-selected="filter === f.key"
        @click="filter = f.key"
      >
        {{ f.label }}
        <span class="tab-count">{{ countOf(f.key) }}</span>
      </button>
    </div>

    <div v-if="loading" class="card empty"><p class="muted">예약 내역을 불러오는 중이에요…</p></div>

    <section v-else-if="loadError" class="card empty">
      <p class="empty-title">예약 내역을 불러오지 못했어요.</p>
      <p class="muted">{{ loadError }}</p>
      <button type="button" class="btn btn-outline" @click="load">다시 시도</button>
    </section>

    <section v-else-if="filtered.length === 0" class="card empty">
      <p class="empty-title">{{ emptyMessage }}</p>
      <p class="muted">원하는 날짜의 열차를 조회해서 예약해 보세요.</p>
      <RouterLink to="/trains" class="btn btn-primary">열차 조회하기</RouterLink>
    </section>

    <ul v-else class="list">
      <li v-for="r in filtered" :key="r.reservationId">
        <RouterLink
          :to="{ name: 'reservation-detail', params: { reservationId: r.reservationId } }"
          class="card item"
          :class="{ dim: r.reservationStatus === '예약취소' }"
        >
          <div class="date-box">
            <span class="month">{{ dateParts(r.runDate).month }}월</span>
            <span class="day">{{ dateParts(r.runDate).day }}</span>
            <span class="weekday">{{ dateParts(r.runDate).weekday }}요일</span>
          </div>

          <div class="body">
            <div class="body-top">
              <span class="chip" :class="chipClass(r.reservationStatus)">{{ r.reservationStatus }}</span>
              <span v-if="r.reservationStatus === '예약확정' && isPast(r)" class="chip chip-off">지난 열차</span>
              <span class="code">{{ r.reservationCode }}</span>
            </div>
            <div class="route">
              <span class="stop"><strong>{{ r.departureTime }}</strong> {{ r.departureStationName }}</span>
              <span class="arrow" aria-hidden="true">→</span>
              <span class="stop"><strong>{{ r.arrivalTime }}</strong> {{ r.arrivalStationName }}</span>
            </div>
            <div class="meta">
              <span class="badge">{{ r.trainNo }}</span>
              <span>승객 {{ r.passengerCount }}명</span>
            </div>
          </div>

          <div class="side">
            <strong class="amount">{{ won(r.totalAmount) }}</strong>
            <span v-if="r.reservationStatus === '예약대기'" class="cta">결제하기 ›</span>
            <span v-else class="more">상세 보기 ›</span>
          </div>
        </RouterLink>
      </li>
    </ul>
  </div>
</template>

<style scoped>
.page {
  max-width: 880px;
  margin: 0 auto;
  display: flex;
  flex-direction: column;
  gap: 16px;
}
.page-head {
  display: flex;
  justify-content: space-between;
  align-items: flex-end;
  gap: 12px;
  padding: 0 4px;
}
.title {
  font-size: 1.6rem;
}
.subtitle {
  margin: 4px 0 0;
  color: var(--color-text-sub);
}
.new-btn {
  height: 40px;
  text-decoration: none;
}
.muted {
  margin: 0;
  color: var(--color-text-sub);
}

.waiting-alert {
  background: #fff6e0;
  color: #7a4d00;
}

/* ---------- 탭 ---------- */
.tabs {
  display: flex;
  gap: 6px;
  overflow-x: auto;
  padding: 0 2px 2px;
}
.tab {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  height: 38px;
  padding: 0 14px;
  font: inherit;
  font-weight: 600;
  white-space: nowrap;
  color: var(--color-text-sub);
  background: var(--color-surface);
  border: 1px solid var(--color-border);
  border-radius: 999px;
  cursor: pointer;
  transition: background 0.15s, color 0.15s, border-color 0.15s;
}
.tab:hover {
  border-color: var(--color-primary);
}
.tab.active {
  background: var(--color-text);
  border-color: var(--color-text);
  color: #fff;
}
.tab-count {
  min-width: 20px;
  padding: 0 6px;
  border-radius: 999px;
  background: var(--color-bg);
  color: var(--color-text-sub);
  font-size: 0.78rem;
  text-align: center;
}
.tab.active .tab-count {
  background: rgba(255, 255, 255, 0.2);
  color: #fff;
}

/* ---------- 빈 화면 ---------- */
.empty {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 8px;
  padding: 52px 24px;
  text-align: center;
}
.empty-title {
  margin: 0;
  font-weight: 600;
}
.empty .btn {
  margin-top: 12px;
  text-decoration: none;
}

/* ---------- 목록 ---------- */
.list {
  list-style: none;
  margin: 0;
  padding: 0;
  display: flex;
  flex-direction: column;
  gap: 12px;
}
.item {
  display: flex;
  align-items: center;
  gap: 20px;
  padding: 18px 22px;
  color: inherit;
  text-decoration: none;
  border: 1px solid transparent;
  transition: border-color 0.15s, transform 0.15s, box-shadow 0.15s;
}
.item:hover {
  text-decoration: none;
  border-color: var(--color-primary);
  transform: translateY(-1px);
}
.item:focus-visible {
  outline: none;
  box-shadow: var(--focus-ring), var(--shadow-card);
}
.item.dim .date-box,
.item.dim .route,
.item.dim .amount {
  opacity: 0.5;
}
.item.dim .amount {
  text-decoration: line-through;
}

.date-box {
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  width: 68px;
  height: 76px;
  flex-shrink: 0;
  border-radius: 12px;
  background: var(--color-primary-soft);
  color: var(--color-primary);
  line-height: 1.15;
}
.month {
  font-size: 0.78rem;
  font-weight: 600;
}
.day {
  font-size: 1.6rem;
  font-weight: 800;
}
.weekday {
  font-size: 0.72rem;
}

.body {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 6px;
}
.body-top {
  display: flex;
  align-items: center;
  gap: 6px;
  flex-wrap: wrap;
}
.code {
  margin-left: 4px;
  font-size: 0.82rem;
  color: var(--color-text-muted);
}
.route {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
  color: var(--color-text-sub);
}
.stop strong {
  margin-right: 2px;
  font-size: 1.15rem;
  color: var(--color-text);
}
.arrow {
  color: var(--color-text-muted);
}
.meta {
  display: flex;
  align-items: center;
  gap: 10px;
  font-size: 0.85rem;
  color: var(--color-text-sub);
}
.badge {
  padding: 1px 8px;
  border-radius: 6px;
  background: var(--color-bg);
  font-weight: 600;
}

.side {
  display: flex;
  flex-direction: column;
  align-items: flex-end;
  gap: 6px;
  flex-shrink: 0;
}
.amount {
  font-size: 1.15rem;
}
.cta {
  font-size: 0.85rem;
  font-weight: 700;
  color: var(--color-primary);
}
.more {
  font-size: 0.85rem;
  color: var(--color-text-muted);
}

/* ---------- 좁은 화면 ---------- */
@media (max-width: 560px) {
  .item {
    flex-wrap: wrap;
    gap: 14px;
    padding: 16px;
  }
  .date-box {
    width: 56px;
    height: 64px;
  }
  .day {
    font-size: 1.35rem;
  }
  .side {
    width: 100%;
    flex-direction: row;
    justify-content: space-between;
    align-items: center;
    padding-top: 12px;
    border-top: 1px solid var(--color-border);
  }
}
</style>
