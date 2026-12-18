import http from './request'

export const getLogs = (limit = 200) => http.get('/api/logs', { params: { limit } })
