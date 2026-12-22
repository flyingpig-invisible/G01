import axios from 'axios'
import { ElMessage } from './toast'
import router from '../router'

const request = axios.create({
  baseURL: '/api',
  timeout: 120000
})

request.interceptors.request.use((config) => {
  const token = localStorage.getItem('kb_token')
  if (token) {
    config.headers.Authorization = `Bearer ${token}`
  }
  return config
})

function isLoginRequest(config) {
  return !!config && /\/auth\/login(?:\?|$)/.test(config.url || '')
}

function buildError(body, status, config) {
  const data = body && typeof body === 'object' ? body : {}
  const err = new Error(data.message || `请求失败（HTTP ${status}）`)
  err.code = data.code
  err.serverMessage = data.message || ''
  err.httpStatus = status
  err.method = config && config.method ? config.method.toUpperCase() : ''
  err.requestPath = ((config && config.baseURL) || '') + ((config && config.url) || '')
  return err
}

request.interceptors.response.use(
  (response) => {
    // 204 No Content（如删除接口）没有响应体
    if (response.status === 204 || response.data === '' || response.data == null) {
      return null
    }
    const body = response.data
    if (body && body.code === 1000) {
      return body.data
    }
    const err = buildError(body, response.status, response.config)
    if (err.code === 2001 && !isLoginRequest(response.config)) {
      logout()
      ElMessage.error('登录已过期，请重新登录')
    } else {
      ElMessage.error(err.serverMessage || err.message || '请求失败')
    }
    return Promise.reject(err)
  },
  (error) => {
    const response = error.response
    if (!response) {
      ElMessage.error('网络异常：' + (error.message || '请稍后重试'))
      return Promise.reject(error)
    }
    const config = response.config || error.config || {}
    const status = response.status
    const err = buildError(response.data, status, config)
    if (status === 401) {
      if (isLoginRequest(config)) {
        // 登录接口的 401 是账号或密码错误，不按「登录过期」处理
        ElMessage.error(err.serverMessage || '用户名或密码错误')
      } else {
        logout()
        ElMessage.error('登录已过期，请重新登录')
      }
    } else {
      ElMessage.error(err.serverMessage || err.message || `请求失败（HTTP ${status}）`)
    }
    return Promise.reject(err)
  }
)

function logout() {
  localStorage.removeItem('kb_token')
  localStorage.removeItem('kb_user')
  if (router.currentRoute.value.path !== '/login') {
    router.push('/login')
  }
}

export default request
