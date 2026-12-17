<script setup>
// 9. 예약 상세 GET /api/reservations/{reservationId}?memberId=
// 7. 결제하기 POST /api/reservations/{reservationId}/payment
// 10. 예약 취소 POST /api/reservations/{reservationId}/cancel
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { api } from '@/api/client'
import { auth } from '@/auth'
import { chipClass, formatDate, won } from '@/utils/format'

const route = useRoute()
const router = useRouter()
const reservationId = route.params.reservationId

const detail = ref(null)
const loading = ref(true)
const loadError = ref('')

// 화면 위쪽 안내 (예약 직후, 결제 완료, 취소 완료)
const notice = ref(route.query.reserved === '1' ? 'reserved' : '')
const refundResult = ref(null)

const PAYMENT_METHODS = [
  { value: '카드', desc: '신용·체크카드' },
  { value: '계좌이체', desc: '실시간 계좌이체' },
]
const paymentMethod = ref('카드')
const paying = ref(false)
const payError = ref('')

const confirmingCancel = ref(false)
const cancelling = ref(false)
const cancelError = ref('')

async function load() {
  loadError.value = ''
  try {
    detail.value = await api.get(`/api/reservations/${reservationId}`, { memberId: auth.memberId })
  } catch (e) {
    detail.value = null
    loadError.value = e.code === 'RESERVATION_NOT_FOUND' ? '예약을 찾을 수 없어요.' : e.message
  } finally {
    loading.value = false
  }
}
onMounted(load)

// ---------- 화면 계산 ----------
const status = computed(() => detail.value?.reservationStatus)
const isWaiting = computed(() => status.value === '예약대기')
const isCancelled = computed(() => status.value === '예약취소')

// 결제 전에는 payment 가 null 이라 승객별 운임을 더해서 보여준다
const totalAmount = computed(() => {
  if (!detail.value) return null
  if (detail.value.payment) return detail.value.payment.paymentAmount
  return detail.value.passengers.reduce((sum, p) => sum + Number(p.fareAmount), 0)
})

// 출발 일시 = 운행 날짜 + 승객이 타는 역의 출발 시간
const departureAt = computed(() => {
  if (!detail.value) return null
  const [y, m, d] = detail.value.runDate.split('-').map(Number)
  const [hh, mm] = detail.value.departureTime.split(':').map(Number)
  return new Date(y, m - 1, d, hh, mm)
})
// 결제 마감 = 출발 10분 전 (명세의 시간 정책)
const payDeadline = computed(() => {
  if (!departureAt.value) return ''
  const t = new Date(departureAt.value.getTime() - 10 * 60 * 1000)
  const pad = (n) => String(n).padStart(2, '0')
  return `${t.getMonth() + 1}월 ${t.getDate()}일 ${pad(t.getHours())}:${pad(t.getMinutes())}`
})

// ---------- 결제하기 ----------
async function pay() {
  payError.value = ''
  paying.value = true
  try {
    await api.post(`/api/reservations/${reservationId}/payment`, {
      memberId: auth.memberId,
      paymentMethod: paymentMethod.value,
    })
    notice.value = 'paid'
    await load()
  } catch (e) {
    if (e.code === 'ALREADY_PAID' || e.code === 'RESERVATION_CANCELLED') {
      // 다른 탭에서 이미 결제했거나, 마감까지 결제하지 않아 자동 취소된 경우: 최신 상태를 다시 보여준다
      await load()
    }
    payError.value =
      e.code === 'RESERVATION_CLOSED' ? '결제가 마감됐어요. (출발 10분 전까지만 결제할 수 있어요)' : e.message
  } finally {
    paying.value = false
  }
}

// ---------- 예약 취소 ----------
async function cancel() {
  cancelError.value = ''
  cancelling.value = true
  try {
    const result = await api.post(`/api/reservations/${reservationId}/cancel`, { memberId: auth.memberId })
    refundResult.value = result.refundAmount
    notice.value = 'cancelled'
    confirmingCancel.value = false
    await load()
  } catch (e) {
    if (e.code === 'ALREADY_CANCELLED') await load()
    cancelError.value = e.code === 'ALREADY_DEPARTED' ? '열차가 이미 출발해서 취소할 수 없어요.' : e.message
  } finally {
    cancelling.value = false
  }
}
</script>

<template>
  <div class="page">
    <RouterLink to="/reservations" class="back">← 내 예약 목록</RouterLink>

    <div v-if="loading" class="card notice-card"><p class="muted">예약 정보를 불러오는 중이에요…</p></div>

    <section v-else-if="loadError" class="card notice-card">
      <p class="notice-title">{{ loadError }}</p>
      <p class="muted">예약 번호를 다시 확인하거나 내 예약 목록에서 골라 주세요.</p>
      <button type="button" class="btn btn-primary" @click="router.push('/reservations')">내 예약 목록</button>
    </section>

    <template v-else-if="detail">
      <!-- 안내 -->
      <p v-if="notice === 'reserved' && isWaiting" class="alert alert-success">
        좌석을 예약했어요. <strong>{{ payDeadline }}</strong>까지 결제해야 예약이 확정돼요.
      </p>
      <p v-else-if="notice === 'paid' && status === '예약확정'" class="alert alert-success">
        결제가 완료되어 예약이 확정됐어요. 승차권이 발급됐어요.
      </p>
      <p v-else-if="notice === 'cancelled'" class="alert alert-success">
        예약을 취소했어요.
        <template v-if="Number(refundResult) > 0">결제 금액 {{ won(refundResult) }}을 환불했어요.</template>
      </p>

      <!-- 예약 요약 -->
      <section class="card summary">
        <div class="summary-top">
          <div>
            <p class="label">예약번호</p>
            <p class="code">{{ detail.reservationCode }}</p>
          </div>
          <span class="chip chip-lg" :class="chipClass(status)">{{ status }}</span>
        </div>

        <div class="journey">
          <div class="journey-meta">
            <span class="badge">{{ detail.trainNo }}</span>
            <span>{{ formatDate(detail.runDate) }}</span>
          </div>
          <div class="journey-route">
            <div class="stop">
              <strong>{{ detail.departureTime }}</strong>
              <span>{{ detail.departureStationName }}</span>
            </div>
            <div class="line" aria-hidden="true"></div>
            <div class="stop">
              <strong>{{ detail.arrivalTime }}</strong>
              <span>{{ detail.arrivalStationName }}</span>
            </div>
          </div>
        </div>
      </section>

      <div class="layout">
        <!-- 승객·좌석 -->
        <section class="card">
          <h3 class="section-title">승객 {{ detail.passengers.length }}명</h3>
          <ul class="passengers">
            <li v-for="(p, i) in detail.passengers" :key="i" class="passenger">
              <div class="passenger-main">
                <span class="name">{{ p.passengerName }}</span>
                <span class="seat">
                  {{ p.carNo }}호차 {{ p.seatNo }}
                  <span class="seat-class" :class="{ premium: p.seatClass === '특실' }">{{ p.seatClass }}</span>
                </span>
              </div>
              <div class="passenger-side">
                <span class="fare">{{ won(p.fareAmount) }}</span>
                <span v-if="p.ticketStatus" class="chip" :class="chipClass(p.ticketStatus)">
                  승차권 {{ p.ticketStatus }}
                </span>
              </div>
            </li>
          </ul>
          <div class="total">
            <span>총 금액</span>
            <strong>{{ won(totalAmount) }}</strong>
          </div>
        </section>

        <!-- 결제 -->
        <section class="card pay-card">
          <h3 class="section-title">결제</h3>

          <!-- 결제 전 -->
          <template v-if="isWaiting">
            <p class="deadline">
              결제 마감 <strong>{{ payDeadline }}</strong>
              <span class="muted">· 마감까지 결제하지 않으면 자동으로 취소돼요.</span>
            </p>
            <div class="methods" role="radiogroup" aria-label="결제 수단">
              <label v-for="m in PAYMENT_METHODS" :key="m.value" class="method" :class="{ active: paymentMethod === m.value }">
                <input v-model="paymentMethod" type="radio" name="paymentMethod" :value="m.value" />
                <span class="method-name">{{ m.value }}</span>
                <span class="method-desc">{{ m.desc }}</span>
              </label>
            </div>
            <p class="muted small">실제 결제는 이뤄지지 않아요. 버튼을 누르면 결제 완료로 처리돼요.</p>
            <p v-if="payError" class="alert alert-error">{{ payError }}</p>
            <button type="button" class="btn btn-primary btn-block" :disabled="paying" @click="pay">
              {{ paying ? '결제하는 중…' : `${won(totalAmount)} 결제하기` }}
            </button>
          </template>

          <!-- 결제 후 -->
          <dl v-else-if="detail.payment" class="pay-info">
            <div>
              <dt>결제 상태</dt>
              <dd><span class="chip" :class="chipClass(detail.payment.paymentStatus)">{{ detail.payment.paymentStatus }}</span></dd>
            </div>
            <div>
              <dt>결제 수단</dt>
              <dd>{{ detail.payment.paymentMethod }}</dd>
            </div>
            <div>
              <dt>결제 금액</dt>
              <dd>{{ won(detail.payment.paymentAmount) }}</dd>
            </div>
            <template v-if="detail.payment.refundAmount != null">
              <div>
                <dt>환불 금액</dt>
                <dd class="refund">{{ won(detail.payment.refundAmount) }}</dd>
              </div>
              <div>
                <dt>환불 일시</dt>
                <dd>{{ detail.payment.refundedAt }}</dd>
              </div>
            </template>
          </dl>

          <!-- 결제 전에 취소된 예약 -->
          <p v-else class="muted">결제하지 않고 취소된 예약이에요.</p>

          <!-- 예약 취소 -->
          <div v-if="!isCancelled" class="cancel-area">
            <button
              v-if="!confirmingCancel"
              type="button"
              class="btn btn-danger-outline btn-block"
              @click="confirmingCancel = true; cancelError = ''"
            >
              예약 취소
            </button>
            <div v-else class="confirm">
              <p class="confirm-title">예약을 취소할까요?</p>
              <p class="muted small">
                <template v-if="detail.payment">결제한 {{ won(detail.payment.paymentAmount) }}을 전액 환불해요.</template>
                <template v-else>결제 전이라 환불할 금액은 없어요.</template>
                취소한 뒤에는 되돌릴 수 없어요.
              </p>
              <div class="confirm-actions">
                <button type="button" class="btn btn-ghost" :disabled="cancelling" @click="confirmingCancel = false">
                  돌아가기
                </button>
                <button type="button" class="btn btn-danger" :disabled="cancelling" @click="cancel">
                  {{ cancelling ? '취소하는 중…' : '예약 취소하기' }}
                </button>
              </div>
            </div>
            <p v-if="cancelError" class="alert alert-error">{{ cancelError }}</p>
          </div>
        </section>
      </div>
    </template>
  </div>
</template>

<style scoped>
.page {
  max-width: 960px;
  margin: 0 auto;
  display: flex;
  flex-direction: column;
  gap: 16px;
}
.back {
  align-self: flex-start;
  color: var(--color-text-sub);
  font-weight: 500;
}
.muted {
  margin: 0;
  color: var(--color-text-sub);
}
.small {
  font-size: 0.85rem;
}
.notice-card {
  text-align: center;
  padding: 48px 24px;
}
.notice-title {
  margin: 0 0 6px;
  font-weight: 600;
}
.notice-card .muted {
  margin-bottom: 20px;
}
.notice-card .muted:last-child {
  margin-bottom: 0;
}

/* ---------- 예약 요약 ---------- */
.summary {
  padding: 24px 28px;
}
.summary-top {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  gap: 12px;
  padding-bottom: 18px;
  border-bottom: 1px solid var(--color-border);
}
.label {
  margin: 0;
  font-size: 0.82rem;
  color: var(--color-text-muted);
}
.code {
  margin: 2px 0 0;
  font-size: 1.35rem;
  font-weight: 700;
  letter-spacing: 0.01em;
}
.chip-lg {
  padding: 5px 14px;
  font-size: 0.9rem;
}
.journey {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 20px;
  padding-top: 18px;
  flex-wrap: wrap;
}
.journey-meta {
  display: flex;
  align-items: center;
  gap: 10px;
  font-weight: 600;
}
.badge {
  padding: 3px 10px;
  border-radius: 6px;
  background: var(--color-primary-soft);
  color: var(--color-primary);
  font-size: 0.85rem;
  font-weight: 700;
}
.journey-route {
  display: flex;
  align-items: center;
  gap: 16px;
}
.stop {
  display: flex;
  flex-direction: column;
}
.stop strong {
  font-size: 1.5rem;
  line-height: 1.2;
}
.stop span {
  font-size: 0.88rem;
  color: var(--color-text-sub);
}
.line {
  width: 90px;
  border-top: 1px dashed var(--color-border);
}

/* ---------- 2단 ---------- */
.layout {
  display: grid;
  grid-template-columns: 1fr 340px;
  gap: 16px;
  align-items: start;
}
.layout > * {
  min-width: 0;
  padding: 24px;
}
.section-title {
  margin-bottom: 14px;
  font-size: 1.05rem;
}

/* ---------- 승객 ---------- */
.passengers {
  list-style: none;
  margin: 0;
  padding: 0;
}
.passenger {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 12px;
  padding: 14px 0;
  border-bottom: 1px solid var(--color-border);
}
.passenger:first-child {
  padding-top: 0;
}
.passenger-main {
  display: flex;
  flex-direction: column;
  gap: 2px;
}
.name {
  font-weight: 600;
}
.seat {
  font-size: 0.9rem;
  color: var(--color-text-sub);
}
.seat-class {
  margin-left: 4px;
  font-size: 0.82rem;
}
.seat-class.premium {
  color: #9a6b00;
}
.passenger-side {
  display: flex;
  flex-direction: column;
  align-items: flex-end;
  gap: 4px;
}
.fare {
  font-weight: 600;
}
.total {
  display: flex;
  justify-content: space-between;
  align-items: baseline;
  padding-top: 16px;
}
.total strong {
  font-size: 1.4rem;
  color: var(--color-primary);
}

/* ---------- 결제 ---------- */
.pay-card {
  display: flex;
  flex-direction: column;
  gap: 14px;
}
.pay-card .section-title {
  margin-bottom: 0;
}
.deadline {
  margin: 0;
  padding: 12px 14px;
  border-radius: var(--radius);
  background: #fff6e0;
  color: #7a4d00;
  font-size: 0.9rem;
}
.deadline .muted {
  color: #9a6200;
  font-size: 0.82rem;
}
.methods {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 8px;
}
.method {
  position: relative;
  display: flex;
  flex-direction: column;
  gap: 2px;
  padding: 12px 14px;
  border: 1px solid var(--color-border);
  border-radius: var(--radius);
  cursor: pointer;
  transition: border-color 0.15s, background 0.15s;
}
.method input {
  position: absolute;
  opacity: 0;
  pointer-events: none;
}
.method:hover {
  border-color: var(--color-primary);
}
.method.active {
  border-color: var(--color-primary);
  background: var(--color-primary-soft);
}
.method:has(input:focus-visible) {
  box-shadow: var(--focus-ring);
}
.method-name {
  font-weight: 700;
}
.method.active .method-name {
  color: var(--color-primary);
}
.method-desc {
  font-size: 0.8rem;
  color: var(--color-text-sub);
}

.pay-info {
  margin: 0;
  display: flex;
  flex-direction: column;
  gap: 10px;
}
.pay-info > div {
  display: flex;
  justify-content: space-between;
  align-items: center;
}
.pay-info dt {
  color: var(--color-text-sub);
  font-size: 0.92rem;
}
.pay-info dd {
  margin: 0;
  font-weight: 600;
}
.refund {
  color: var(--color-danger);
}

.cancel-area {
  display: flex;
  flex-direction: column;
  gap: 10px;
  padding-top: 14px;
  border-top: 1px solid var(--color-border);
}
.confirm {
  padding: 14px;
  border-radius: var(--radius);
  background: var(--color-danger-soft);
}
.confirm-title {
  margin: 0 0 4px;
  font-weight: 700;
  color: var(--color-danger);
}
.confirm-actions {
  display: flex;
  justify-content: flex-end;
  gap: 8px;
  margin-top: 12px;
}
.confirm-actions .btn {
  height: 40px;
}

/* ---------- 좁은 화면 ---------- */
@media (max-width: 820px) {
  .layout {
    grid-template-columns: 1fr;
  }
}
@media (max-width: 480px) {
  .summary,
  .layout > * {
    padding: 18px;
  }
  .line {
    width: 40px;
  }
}
</style>
