const STORAGE_KEY = 'doc_center_last_login'

interface LoginHistory {
  userId: number
  exitPath: string | null
}

function readHistory(): LoginHistory | null {
  try {
    const history = JSON.parse(localStorage.getItem(STORAGE_KEY) ?? 'null') as LoginHistory | null
    return history && typeof history.userId === 'number' ? history : null
  } catch {
    return null
  }
}

function writeHistory(history: LoginHistory): void {
  try {
    localStorage.setItem(STORAGE_KEY, JSON.stringify(history))
  } catch {
    // 浏览器禁止写入时，仍可正常登录和退出。
  }
}

export function recordLogin(userId: number): string | null {
  const previous = readHistory()
  if (previous?.userId === userId && typeof previous.exitPath === 'string') {
    return previous.exitPath
  }
  writeHistory({ userId, exitPath: null })
  return null
}

export function recordLogout(userId: number, exitPath: string | null): void {
  const previous = readHistory()
  if (!previous || previous.userId === userId) {
    writeHistory({ userId, exitPath })
  }
}
