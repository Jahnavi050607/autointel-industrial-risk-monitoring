// All backend calls in one place, so components never build URLs themselves.
import { api, download } from './api'

const get = (url, params) => api.get(url, { params }).then((r) => r.data)
const post = (url, body) => api.post(url, body).then((r) => r.data)

export const authApi = {
  login: (body) => post('/auth/login', body),
  signup: (body) => post('/auth/signup', body),
  me: () => get('/auth/me'),
  roles: () => get('/auth/roles'),
  users: () => get('/auth/users'),
  updateUser: (id, body) => api.patch(`/auth/users/${id}`, body).then((r) => r.data),
}

export const dashboardApi = { get: () => get('/dashboard') }

export const factoryApi = {
  filters: () => get('/factory/filters'),
  overview: (params) => get('/factory/overview', params),
}

export const riskApi = {
  list: (params) => get('/risks', params),
  detail: (key) => get('/risks/detail', { key }),
  impact: () => get('/impact'),
  saveAssumptions: (body) => api.put('/impact/assumptions', body).then((r) => r.data),
}

export const aiApi = {
  status: () => get('/ai/status'),
  recommend: (risk_key, refresh = false) => post('/ai/recommend', { risk_key, refresh }),
  conversations: () => get('/ai/conversations'),
  newConversation: () => post('/ai/conversations'),
  conversation: (id) => get(`/ai/conversations/${id}`),
  deleteConversation: (id) => api.delete(`/ai/conversations/${id}`),
  send: (id, message) => post(`/ai/conversations/${id}/messages`, { message }),
}

export const alertApi = {
  list: (params) => get('/alerts', params),
  detail: (id) => get(`/alerts/${id}`),
  act: (id, action, body = {}) => post(`/alerts/${id}/${action}`, body),
}

export const reportApi = {
  summary: () => get('/reports/summary'),
  csv: (name) => download(`/reports/download/${name}.csv`, `autointel_${name}.csv`),
  pdf: () => download('/reports/download/report.pdf', 'autointel_report.pdf'),
}

export const datasetApi = {
  list: () => get('/datasets'),
  preview: (key, rows = 25) => get(`/datasets/${key}/preview`, { rows }),
  upload: (file, dataset, onUploadProgress) => {
    const form = new FormData()
    form.append('file', file)
    if (dataset) form.append('dataset', dataset)
    return api.post('/datasets/upload', form, { onUploadProgress }).then((r) => r.data)
  },
  refresh: () => post('/datasets/refresh'),
  uploads: () => get('/datasets/uploads/history'),
  runs: () => get('/datasets/runs/history'),
}
