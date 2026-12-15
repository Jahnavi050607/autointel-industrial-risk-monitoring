import axios from 'axios'

// Shared Axios client. In development Vite forwards /api to the Spring Boot backend.
// Set VITE_API_URL in frontend/.env to call a backend on another address.
export const TOKEN_KEY = 'autointel:token'

export const api = axios.create({
  baseURL: import.meta.env.VITE_API_URL ?? '/api',
  timeout: 180000,
})

api.interceptors.request.use((config) => {
  const token = localStorage.getItem(TOKEN_KEY)
  if (token) config.headers.Authorization = `Bearer ${token}`
  return config
})

api.interceptors.response.use(
  (res) => res,
  (error) => {
    if (error.response?.status === 401 && localStorage.getItem(TOKEN_KEY)) {
      localStorage.removeItem(TOKEN_KEY)
      window.dispatchEvent(new Event('autointel:logout'))
    }
    return Promise.reject(error)
  },
)

/** Human-readable message from any API error. */
export function errorMessage(error) {
  if (!error) return ''
  if (error.code === 'ERR_NETWORK') return 'Cannot reach the AUTOINTEL backend. Is it running on http://localhost:8000?'
  if (error.code === 'ECONNABORTED') return 'The request took too long. Please try again.'
  const detail = error.response?.data?.detail
  if (Array.isArray(detail)) return detail.map((d) => `${d.loc?.slice(-1)[0] ?? 'field'}: ${d.msg}`).join('. ')
  return detail || error.message || 'Something went wrong.'
}

/** Downloads a file from an authenticated endpoint. */
export async function download(path, fallbackName) {
  const res = await api.get(path, { responseType: 'blob' })
  const cd = res.headers['content-disposition'] || ''
  const name = /filename="?([^"]+)"?/.exec(cd)?.[1] || fallbackName
  const url = URL.createObjectURL(res.data)
  const a = document.createElement('a')
  a.href = url
  a.download = name
  document.body.appendChild(a)
  a.click()
  a.remove()
  URL.revokeObjectURL(url)
}
