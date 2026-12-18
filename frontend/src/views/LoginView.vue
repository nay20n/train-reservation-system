<script setup>
// 2. 로그인 POST /api/login
import { ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { api } from '@/api/client'
import { auth } from '@/auth'

const route = useRoute()
const router = useRouter()

// 회원가입 직후면 안내 문구를 띄우고 아이디를 채워 둔다
const signedUp = route.query.signedUp === '1'
const loginId = ref(route.query.loginId ?? '')
const password = ref('')
const errorMessage = ref('')
const loading = ref(false)

async function submit() {
  errorMessage.value = ''
  if (!loginId.value || !password.value) {
    errorMessage.value = '아이디와 비밀번호를 입력해 주세요.'
    return
  }
  loading.value = true
  try {
    const result = await api.post('/api/login', { loginId: loginId.value, password: password.value })
    auth.login(result)
    router.push(route.query.redirect || '/trains')
  } catch (e) {
    errorMessage.value = e.message
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <div class="auth-page">
    <section class="card">
      <h2 class="card-title">로그인</h2>
      <p class="card-subtitle">아이디와 비밀번호로 로그인해 주세요.</p>

      <form class="form" @submit.prevent="submit" novalidate>
        <p v-if="signedUp && !errorMessage" class="alert alert-success">회원가입이 완료됐어요. 로그인해 주세요.</p>

        <div class="field">
          <label class="field-label" for="loginId">아이디</label>
          <input id="loginId" v-model.trim="loginId" class="input" autocomplete="username" placeholder="아이디" />
        </div>
        <div class="field">
          <label class="field-label" for="password">비밀번호</label>
          <input
            id="password"
            v-model="password"
            class="input"
            type="password"
            autocomplete="current-password"
            placeholder="비밀번호"
          />
        </div>

        <p v-if="errorMessage" class="alert alert-error">{{ errorMessage }}</p>
        <button type="submit" class="btn btn-primary btn-block" :disabled="loading">
          {{ loading ? '로그인 중…' : '로그인' }}
        </button>
      </form>

      <p class="card-footer">계정이 없으신가요? <RouterLink to="/signup">회원가입</RouterLink></p>
    </section>
  </div>
</template>
