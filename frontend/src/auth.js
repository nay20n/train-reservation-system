// 로그인 정보 저장 (서버는 로그인 상태를 기억하지 않으므로 프론트가 memberId를 보관한다)
import { reactive } from 'vue'

const STORAGE_KEY = 'loginMember'

function load() {
  try {
    return JSON.parse(localStorage.getItem(STORAGE_KEY))
  } catch {
    return null
  }
}

const saved = load()

export const auth = reactive({
  memberId: saved?.memberId ?? null,
  name: saved?.name ?? null,

  get isLoggedIn() {
    return this.memberId != null
  },

  // 로그인 응답 { memberId, name }을 그대로 넘긴다
  login({ memberId, name }) {
    this.memberId = memberId
    this.name = name
    localStorage.setItem(STORAGE_KEY, JSON.stringify({ memberId, name }))
  },

  // 로그아웃 API는 없으므로 프론트에서만 지운다
  logout() {
    this.memberId = null
    this.name = null
    localStorage.removeItem(STORAGE_KEY)
  },
})
