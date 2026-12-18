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
  <header class="header">
    <div class="header-inner">
      <RouterLink to="/" class="logo">
        <span class="logo-mark" aria-hidden="true">
          <svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
            <rect x="5" y="3" width="14" height="14" rx="3" />
            <path d="M5 11h14M9 21l-2-3M15 21l2-3" />
            <circle cx="9" cy="14" r="0.5" fill="currentColor" />
            <circle cx="15" cy="14" r="0.5" fill="currentColor" />
          </svg>
        </span>
        <span class="logo-text">기차 예약</span>
      </RouterLink>

      <nav v-if="auth.isLoggedIn" class="nav">
        <RouterLink to="/trains" class="nav-link">열차 조회</RouterLink>
        <RouterLink to="/reservations" class="nav-link">내 예약</RouterLink>
        <span class="nav-user">{{ auth.name }}님</span>
        <button type="button" class="btn btn-ghost" @click="logout">로그아웃</button>
      </nav>
      <nav v-else class="nav">
        <RouterLink to="/login" class="nav-link">로그인</RouterLink>
        <RouterLink to="/signup" class="btn btn-primary nav-cta">회원가입</RouterLink>
      </nav>
    </div>
  </header>

  <main class="main">
    <!-- 경로(예약 번호 등)가 바뀌면 화면을 새로 만든다. 주소의 ?조회조건 만 바뀔 때는 그대로 둔다 -->
    <RouterView :key="$route.path" />
  </main>
</template>

<style scoped>
.header {
  position: sticky;
  top: 0;
  z-index: 10;
  background: rgba(255, 255, 255, 0.92);
  backdrop-filter: blur(8px);
  border-bottom: 1px solid var(--color-border);
}
.header-inner {
  display: flex;
  justify-content: space-between;
  align-items: center;
  max-width: 1080px;
  height: 64px;
  margin: 0 auto;
  padding: 0 20px;
}
.logo {
  display: flex;
  align-items: center;
  gap: 10px;
  color: var(--color-text);
  text-decoration: none;
}
.logo-mark {
  display: grid;
  place-items: center;
  width: 32px;
  height: 32px;
  border-radius: 9px;
  background: var(--color-primary);
  color: #fff;
}
.logo-text {
  font-size: 1.1rem;
  font-weight: 700;
  letter-spacing: -0.02em;
}
.nav {
  display: flex;
  align-items: center;
  gap: 6px;
}
.nav-link {
  padding: 8px 12px;
  border-radius: 8px;
  color: var(--color-text-sub);
  font-weight: 500;
  text-decoration: none;
}
.nav-link:hover {
  background: var(--color-bg);
  color: var(--color-text);
}
.nav-link.router-link-active {
  color: var(--color-primary);
}
.nav-user {
  margin: 0 6px 0 10px;
  color: var(--color-text-sub);
  font-size: 0.92rem;
}
.nav-cta {
  height: 38px;
  margin-left: 4px;
  text-decoration: none;
}
.logo-text,
.nav-link,
.nav-user {
  white-space: nowrap;
}
.main {
  padding: 24px 20px 64px;
}

/* 좁은 화면(휴대폰): 이름과 로고 글자를 숨겨 메뉴가 한 줄에 들어가게 */
@media (max-width: 480px) {
  .header-inner {
    padding: 0 12px;
  }
  .logo-text,
  .nav-user {
    display: none;
  }
  .nav {
    gap: 2px;
  }
  .nav-link {
    padding: 8px 10px;
  }
  .main {
    padding: 16px 12px 48px;
  }
}
</style>
