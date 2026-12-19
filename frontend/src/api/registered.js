import http from './request'

export const listRegistered = (params) => http.get('/api/registered', { params })
export const getRegistered = (email) => http.get(`/api/registered/${encodeURIComponent(email)}`)
export const deleteRegistered = (email) => http.delete(`/api/registered/${encodeURIComponent(email)}`)
export const bulkDeleteRegistered = (payload) => http.post('/api/registered/bulk_delete', payload)
export const listExportFormats = () => http.get('/api/registered/export/formats')
export const exportRegistered = (payload) => http.post('/api/registered/export', payload)
export const checkLive = (payload) => http.post('/api/registered/check_live', payload)
export const redeemRegistered = (payload) => http.post('/api/registered/redeem', payload)
export const configureTwoFactor = (payload) => http.post('/api/registered/2fa', payload)
export const getRegisteredTwoFactor = (email) =>
  http.get(`/api/registered/${encodeURIComponent(email)}/2fa`)
export const exportMuseAndroid = (payload) => http.post('/api/registered/export/muse', payload)
export const importMuseAndroid = (payload) => http.post('/api/registered/import/muse', payload)
