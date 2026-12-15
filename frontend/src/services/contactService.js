// Contact messages. There is no backend in Phase 1, so messages are kept in this browser's
// localStorage. In a later phase, swap saveContactMessage for an Axios POST to the FastAPI backend.
const KEY = 'autointel:contact-messages'

export function saveContactMessage(message) {
  const entry = { ...message, id: crypto.randomUUID?.() ?? String(Date.now()), createdAt: new Date().toISOString() }
  const all = JSON.parse(localStorage.getItem(KEY) || '[]')
  all.push(entry)
  localStorage.setItem(KEY, JSON.stringify(all))
  return Promise.resolve(entry)
}

export function countContactMessages() {
  try {
    return JSON.parse(localStorage.getItem(KEY) || '[]').length
  } catch {
    return 0
  }
}
