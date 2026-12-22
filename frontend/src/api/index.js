import request from './request'

export const authApi = {
  login: (data) => request.post('/auth/login', data),
  register: (data) => request.post('/auth/register', data),
  me: () => request.get('/auth/me')
}

export const diseaseApi = {
  list: () => request.get('/diseases'),
  create: (data) => request.post('/diseases', data),
  update: (id, data) => request.put(`/diseases/${id}`, data),
  changeStatus: (id, status) => request.put(`/diseases/${id}/status`, null, { params: { status } })
}

export const documentApi = {
  /** 上传页初始化配置（医护/管理员），患者访问返回 2003 */
  uploadOptions: () => request.get('/documents/upload-options'),
  create: (meta, file) => {
    const form = new FormData()
    form.append('meta', new Blob([JSON.stringify(meta)], { type: 'application/json' }))
    form.append('file', file)
    return request.post('/documents', form)
  },
  page: (params) => request.get('/documents', { params }),
  detail: (id) => request.get(`/documents/${id}`),
  changeStatus: (id, data) => request.put(`/documents/${id}/status`, data),
  remove: (id) => request.delete(`/documents/${id}`),
  reindex: () => request.post('/documents/reindex')
}

export const chatApi = {
  sessions: () => request.get('/chat/sessions'),
  messages: (id) => request.get(`/chat/sessions/${id}/messages`),
  ask: (data, provider) => request.post('/chat/ask', data, { params: { provider } }),
  rename: (id, title) => request.put(`/chat/sessions/${id}`, { title }),
  remove: (id) => request.delete(`/chat/sessions/${id}`)
}

export const ticketApi = {
  page: (params) => request.get('/tickets', { params }),
  detail: (id) => request.get(`/tickets/${id}`),
  feedback: (id, data) => request.post(`/tickets/${id}/feedback`, data),
  /** data 可传 { doctorId, remark }，不传则为不指定医生的转人工 */
  transfer: (id, data) => request.put(`/tickets/${id}/transfer`, data || {}),
  transfers: (params) => request.get('/tickets/transfers', { params }),
  answer: (id, data) => request.put(`/tickets/${id}/answer`, data),
  close: (id) => request.put(`/tickets/${id}/close`)
}

export const doctorApi = {
  /** 医生列表，可按科室筛选 */
  list: (department) => request.get('/doctors', { params: department ? { department } : {} }),
  departments: () => request.get('/doctors/departments')
}

export const statApi = {
  overview: () => request.get('/stats/overview'),
  /** 病种统计下钻：按疾病分类的提问量、命中/拒答、命中率、已发布资料数 */
  diseases: () => request.get('/stats/diseases')
}

export const userApi = {
  page: (params) => request.get('/users', { params }),
  changeStatus: (id, status) => request.put(`/users/${id}/status`, null, { params: { status } })
}