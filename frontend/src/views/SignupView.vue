<script setup>
// 1. 회원가입 POST /api/members
// 11. 아이디 중복 확인 GET /api/members/check
import { computed, reactive, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { api } from '@/api/client'

const router = useRouter()

// 명세의 최대 길이 (서버 SignupRequest와 같음)
const MAX = { loginId: 50, password: 72, name: 50, phone: 20 }

const form = reactive({
  loginId: '',
  password: '',
  passwordConfirm: '',
  name: '',
  phone: '',
})

// 중복 확인을 통과한 아이디. 아이디를 바꾸면 다시 확인해야 한다.
const checkedLoginId = ref(null)
const idMessage = ref('')
const checking = ref(false)

const errorMessage = ref('')
const submitting = ref(false)

const isLoginIdChecked = computed(() => checkedLoginId.value !== null && checkedLoginId.value === form.loginId)
const passwordMismatch = computed(() => form.passwordConfirm !== '' && form.password !== form.passwordConfirm)

watch(
  () => form.loginId,
  (value) => {
    if (value !== checkedLoginId.value) {
      checkedLoginId.value = null
      idMessage.value = ''
    }
  },
)

// 다시 입력하기 시작하면 이전 에러 문구는 지운다
watch(form, () => {
  errorMessage.value = ''
})

async function checkLoginId() {
  idMessage.value = ''
  if (!form.loginId) {
    idMessage.value = '아이디를 입력해 주세요.'
    return
  }
  checking.value = true
  try {
    const { available } = await api.get('/api/members/check', { loginId: form.loginId })
    if (available) {
      checkedLoginId.value = form.loginId
      idMessage.value = '사용할 수 있는 아이디예요.'
    } else {
      checkedLoginId.value = null
      idMessage.value = '이미 사용 중인 아이디예요.'
    }
  } catch (e) {
    idMessage.value = e.message
  } finally {
    checking.value = false
  }
}

function validate() {
  if (!form.loginId || !form.password || !form.name) {
    return '아이디, 비밀번호, 이름은 꼭 입력해 주세요.'
  }
  if (!isLoginIdChecked.value) {
    return '아이디 중복 확인을 해 주세요.'
  }
  if (form.password !== form.passwordConfirm) {
    return '비밀번호가 서로 달라요.'
  }
  return ''
}

async function submit() {
  errorMessage.value = validate()
  if (errorMessage.value) return

  submitting.value = true
  try {
    await api.post('/api/members', {
      loginId: form.loginId,
      password: form.password,
      name: form.name,
      phone: form.phone || null, // 선택값: 비어 있으면 null
    })
    router.push({ name: 'login', query: { signedUp: '1', loginId: form.loginId } })
  } catch (e) {
    if (e.code === 'DUPLICATE_LOGIN_ID') {
      // 중복 확인 뒤에 다른 사람이 먼저 가입한 경우
      checkedLoginId.value = null
      idMessage.value = '이미 사용 중인 아이디예요.'
    }
    errorMessage.value = e.message
  } finally {
    submitting.value = false
  }
}
</script>

<template>
  <div class="auth-page">
    <section class="card">
      <h2 class="card-title">회원가입</h2>
      <p class="card-subtitle">간단한 정보만 입력하면 바로 예약할 수 있어요.</p>

      <form class="form" @submit.prevent="submit" novalidate>
        <div class="field">
          <label class="field-label" for="loginId">아이디<span class="required">*</span></label>
          <div class="field-row">
            <input
              id="loginId"
              v-model.trim="form.loginId"
              class="input"
              :class="{ valid: isLoginIdChecked, invalid: idMessage && !isLoginIdChecked }"
              :maxlength="MAX.loginId"
              autocomplete="username"
              placeholder="아이디"
            />
            <button type="button" class="btn btn-outline" :disabled="checking" @click="checkLoginId">
              중복 확인
            </button>
          </div>
          <p v-if="idMessage" class="field-hint" :class="isLoginIdChecked ? 'ok' : 'error'">{{ idMessage }}</p>
        </div>

        <div class="field">
          <label class="field-label" for="password">비밀번호<span class="required">*</span></label>
          <input
            id="password"
            v-model="form.password"
            class="input"
            type="password"
            :maxlength="MAX.password"
            autocomplete="new-password"
            placeholder="비밀번호"
          />
        </div>

        <div class="field">
          <label class="field-label" for="passwordConfirm">비밀번호 확인<span class="required">*</span></label>
          <input
            id="passwordConfirm"
            v-model="form.passwordConfirm"
            class="input"
            :class="{ invalid: passwordMismatch }"
            type="password"
            :maxlength="MAX.password"
            autocomplete="new-password"
            placeholder="비밀번호를 한 번 더 입력"
          />
          <p v-if="passwordMismatch" class="field-hint error">비밀번호가 서로 달라요.</p>
        </div>

        <div class="field">
          <label class="field-label" for="name">이름<span class="required">*</span></label>
          <input
            id="name"
            v-model.trim="form.name"
            class="input"
            :maxlength="MAX.name"
            autocomplete="name"
            placeholder="이름"
          />
        </div>

        <div class="field">
          <label class="field-label" for="phone">휴대폰 번호<span class="optional">선택</span></label>
          <input
            id="phone"
            v-model.trim="form.phone"
            class="input"
            :maxlength="MAX.phone"
            type="tel"
            placeholder="010-1234-5678"
            autocomplete="tel"
          />
        </div>

        <p v-if="errorMessage" class="alert alert-error">{{ errorMessage }}</p>
        <button type="submit" class="btn btn-primary btn-block" :disabled="submitting">
          {{ submitting ? '가입하는 중…' : '가입하기' }}
        </button>
      </form>

      <p class="card-footer">이미 계정이 있으신가요? <RouterLink to="/login">로그인</RouterLink></p>
    </section>
  </div>
</template>
