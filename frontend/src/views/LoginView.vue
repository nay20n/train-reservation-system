<script setup>
// 2. 로그인 POST /api/login
import { ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { api } from '@/api/client'
import { auth } from '@/auth'

const route = useRoute()
const router = useRouter()

const loginId = ref('')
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
  <section>
    <h2>로그인</h2>
    <form @submit.prevent="submit">
      <label>아이디 <input v-model.trim="loginId" autocomplete="username" /></label>
      <label>비밀번호 <input v-model="password" type="password" autocomplete="current-password" /></label>
      <p v-if="errorMessage" class="error">{{ errorMessage }}</p>
      <button type="submit" :disabled="loading">로그인</button>
    </form>
    <p>계정이 없으신가요? <RouterLink to="/signup">회원가입</RouterLink></p>
  </section>
</template>

<style scoped>
form {
  display: flex;
  flex-direction: column;
  gap: 8px;
  max-width: 320px;
}
.error {
  color: #c62828;
}
</style>
