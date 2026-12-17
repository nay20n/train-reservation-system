import { createRouter, createWebHashHistory } from 'vue-router'
import { auth } from '@/auth'

// 화면 흐름: 회원가입 → 로그인 → 열차 조회 → 좌석 선택 → 예약 → 결제 → 예약 내역 → 취소
const routes = [
  { path: '/', redirect: '/trains' },
  { path: '/signup', name: 'signup', component: () => import('@/views/SignupView.vue') },
  { path: '/login', name: 'login', component: () => import('@/views/LoginView.vue') },
  {
    path: '/trains',
    name: 'train-search',
    component: () => import('@/views/TrainSearchView.vue'),
    meta: { requiresAuth: true },
  },
  {
    path: '/train-runs/:trainRunId/seats',
    name: 'seat-select',
    component: () => import('@/views/SeatSelectView.vue'),
    meta: { requiresAuth: true },
  },
  {
    path: '/reservations',
    name: 'reservation-list',
    component: () => import('@/views/ReservationListView.vue'),
    meta: { requiresAuth: true },
  },
  {
    path: '/reservations/:reservationId',
    name: 'reservation-detail',
    component: () => import('@/views/ReservationDetailView.vue'),
    meta: { requiresAuth: true },
  },
  { path: '/:pathMatch(.*)*', redirect: '/' },
]

const router = createRouter({
  // 해시 방식(/#/trains): Spring이 화면을 서빙할 때 새로고침해도 404가 나지 않는다
  history: createWebHashHistory(),
  routes,
})

// 로그인하지 않은 사용자는 로그인 화면으로 보낸다 (명세: 프론트에서 처리)
router.beforeEach((to) => {
  if (to.meta.requiresAuth && !auth.isLoggedIn) {
    return { name: 'login', query: { redirect: to.fullPath } }
  }
})

export default router
