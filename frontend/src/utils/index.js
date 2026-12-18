/**
 * 导出文件下载（Excel/CSV 文件流）
 */
export function downloadBlob(response, fallbackName = 'download') {
  const blob = new Blob([response.data], {
    type: response.headers['content-type'] || 'application/octet-stream'
  })
  const url = URL.createObjectURL(blob)
  const link = document.createElement('a')
  link.href = url
  const disposition = response.headers['content-disposition'] || ''
  const match = disposition.match(/filename\*?=(?:UTF-8'')?["']?([^"';]+)/i)
  const fileName = match ? decodeURIComponent(match[1]) : fallbackName
  link.download = fileName
  document.body.appendChild(link)
  link.click()
  document.body.removeChild(link)
  URL.revokeObjectURL(url)
}

/**
 * 构建查询参数（剔除空值）
 */
export function cleanParams(params) {
  const result = {}
  Object.entries(params || {}).forEach(([k, v]) => {
    if (v !== undefined && v !== null && v !== '') {
      result[k] = v
    }
  })
  return result
}