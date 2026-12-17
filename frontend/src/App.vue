<script setup>
import { useRouter } from 'vue-router'
import { auth } from '@/auth'

const router = useRouter()

function logout() {
  auth.logout()
  router.push('/login')
}
</script>

<template>
  <header>
    <RouterLink to="/" class="logo">🚄 기차 예약</RouterLink>
    <nav v-if="auth.isLoggedIn">
      <RouterLink to="/trains">열차 조회</RouterLink>
      <RouterLink to="/reservations">내 예약</RouterLink>
      <span>{{ auth.name }}님</span>
      <button type="button" @click="logout">로그아웃</button>
    </nav>
    <nav v-else>
      <RouterLink to="/login">로그인</RouterLink>
      <RouterLink to="/signup">회원가입</RouterLink>
    </nav>
  </header>

  <main>
    <RouterView />
  </main>
</template>

<style scoped>
header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 12px 24px;
  border-bottom: 1px solid #ddd;
}
nav {
  display: flex;
  align-items: center;
  gap: 16px;
}
.logo {
  font-weight: bold;
  text-decoration: none;
}
main {
  padding: 24px;
}
</style>
