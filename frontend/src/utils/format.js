// 화면 공통 표시 형식

export const won = (amount) => (amount == null ? '-' : `${Number(amount).toLocaleString('ko-KR')}원`)

const WEEKDAYS = ['일', '월', '화', '수', '목', '금', '토']

// "2026-12-20" → "12월 20일 (일)"
export function formatDate(yyyyMMdd) {
  if (!yyyyMMdd) return ''
  const [y, m, d] = yyyyMMdd.split('-').map(Number)
  return `${m}월 ${d}일 (${WEEKDAYS[new Date(y, m - 1, d).getDay()]})`
}

// 상태값 → 표시 색 (main.css 의 .chip-*)
const CHIP_BY_STATUS = {
  예약대기: 'chip-wait',
  예약확정: 'chip-ok',
  예약취소: 'chip-off',
  결제완료: 'chip-ok',
  환불: 'chip-off',
  발권: 'chip-info',
  취소: 'chip-off',
}
export const chipClass = (status) => CHIP_BY_STATUS[status] ?? 'chip-off'
