// 백엔드 API 호출 공통 함수
// 실패하면 명세의 에러 응답 { code, message }를 담은 ApiError를 던진다.

export class ApiError extends Error {
  constructor(status, code, message) {
    super(message)
    this.status = status
    this.code = code
  }
}

async function request(method, url, body) {
  const options = { method, headers: {} }
  if (body !== undefined) {
    options.headers['Content-Type'] = 'application/json'
    options.body = JSON.stringify(body)
  }

  let res
  try {
    res = await fetch(url, options)
  } catch {
    throw new ApiError(0, 'NETWORK_ERROR', '서버에 연결할 수 없어요. 인터넷 연결이나 서버 상태를 확인해 주세요.')
  }

  const text = await res.text()
  let data = null
  try {
    data = text ? JSON.parse(text) : null
  } catch {
    data = null // JSON이 아닌 응답 (프록시 오류 페이지 등)
  }

  // 개발 서버(vite)는 백엔드(8080)가 꺼져 있으면 502를 돌려준다
  if ([502, 503, 504].includes(res.status) && !data?.code) {
    throw new ApiError(res.status, 'NETWORK_ERROR', '서버에 연결할 수 없어요. 백엔드 서버가 켜져 있는지 확인해 주세요.')
  }

  if (!res.ok) {
    throw new ApiError(res.status, data?.code ?? 'UNKNOWN_ERROR', data?.message ?? '요청을 처리하지 못했습니다.')
  }
  return data
}

function withQuery(url, params) {
  const query = new URLSearchParams(params).toString()
  return query ? `${url}?${query}` : url
}

export const api = {
  get: (url, params = {}) => request('GET', withQuery(url, params)),
  post: (url, body) => request('POST', url, body),
}
