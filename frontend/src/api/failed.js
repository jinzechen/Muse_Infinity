import http from './request'

export const listFailedEmails = (params) => http.get('/api/failed-emails', { params })
export const startFailedRetry = (payload) => http.post('/api/failed-emails/retry', payload)
export const getFailedRetryStatus = () => http.get('/api/failed-emails/retry/status')
export const stopFailedRetry = () => http.post('/api/failed-emails/retry/stop')
export const deleteFailedEmails = (payload) => http.post('/api/failed-emails/delete', payload)
