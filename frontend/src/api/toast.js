/**
 * 极简消息提示，避免额外引入 UI 库
 */
function createToast(message, type) {
  const box = document.createElement('div')
  box.className = `app-toast app-toast--${type}`
  box.textContent = message
  document.body.appendChild(box)
  setTimeout(() => box.classList.add('app-toast--show'), 10)
  setTimeout(() => {
    box.classList.remove('app-toast--show')
    setTimeout(() => box.remove(), 300)
  }, 2600)
}

export const ElMessage = {
  success: (message) => createToast(message, 'success'),
  error: (message) => createToast(message, 'error'),
  info: (message) => createToast(message, 'info')
}