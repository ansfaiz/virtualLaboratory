import axios from 'axios'

// Requests go to /api which Vite proxies to http://localhost:8080/api
const BASE_URL = import.meta.env.VITE_API_URL || '/api'

const apiClient = axios.create({
  baseURL: BASE_URL,
  timeout: 15000,
  headers: {
    'Content-Type': 'application/json',
  },
})

// Request interceptor — attach JWT to every request
apiClient.interceptors.request.use(
  (config) => {
    const token = localStorage.getItem('vlab_token')
    if (token) {
      config.headers.Authorization = `Bearer ${token}`
    }
    return config
  },
  (error) => Promise.reject(error)
)

// Public Permit-All endpoints where a 401 should NOT trigger a session logout redirect
function isPublicAuthRequest(config) {
  const method = (config?.method || 'get').toUpperCase()
  const rawUrl = (config?.url || '').split('?')[0]
  const path = rawUrl.startsWith('/api/') ? rawUrl.slice(4) : rawUrl
  if (method === 'GET') {
    return path === '/colleges/approved'
      || path === '/colleges/approved/'
      || /^\/colleges\/[^/]+\/departments\/?$/.test(path)
  }
  if (method !== 'POST') return false
  return path === '/auth/login'
    || path === '/auth/logout'
    || path === '/auth/register'
    || path === '/auth/register/'
    || path === '/users'
    || path === '/users/'
    || path === '/colleges/register'
    || path === '/colleges/register/'
}

// Response interceptor — redirect to /login on 401 for protected routes only
apiClient.interceptors.response.use(
  (response) => response,
  (error) => {
    const isPublic = isPublicAuthRequest(error.config)

    if (error.response?.status === 401 && !isPublic) {
      localStorage.removeItem('vlab_token')
      localStorage.removeItem('vlab_user')
      if (window.location.pathname !== '/login') {
        window.location.href = '/login'
      }
    }
    return Promise.reject(error)
  }
)

export default apiClient
