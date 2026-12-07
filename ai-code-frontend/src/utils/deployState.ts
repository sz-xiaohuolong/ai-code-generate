export type DeployStatus = 'idle' | 'deploying' | 'success' | 'error'

export interface DeployFeedbackState {
  status: DeployStatus
  deployedUrl: string
  errorMessage: string
}

export function createDeployState(existingDeployUrl = ''): DeployFeedbackState {
  return {
    status: existingDeployUrl ? 'success' : 'idle',
    deployedUrl: existingDeployUrl,
    errorMessage: '',
  }
}

export function beginDeploy(state: DeployFeedbackState): DeployFeedbackState | null {
  if (state.status === 'deploying') return null
  return {
    status: 'deploying',
    deployedUrl: state.deployedUrl,
    errorMessage: '',
  }
}

export function finishDeploySuccess(url: string): DeployFeedbackState {
  return {
    status: 'success',
    deployedUrl: url,
    errorMessage: '',
  }
}

export function finishDeployError(previousUrl: string, errorMessage: string): DeployFeedbackState {
  return {
    status: 'error',
    deployedUrl: previousUrl,
    errorMessage: errorMessage.trim() || '部署失败，请检查服务状态后重试',
  }
}

export function resolveDeployedWorkUrl(
  state: Pick<DeployFeedbackState, 'deployedUrl'>,
  app: { id?: string | number; deployKey?: string },
  currentAppId: string,
  buildDeployUrl: (deployKey?: string) => string,
): string {
  if (state.deployedUrl) return state.deployedUrl
  if (!currentAppId || String(app.id ?? '') !== currentAppId) return ''
  return buildDeployUrl(app.deployKey)
}

export function extractDeployErrorMessage(error: unknown): string {
  if (typeof error === 'object' && error !== null) {
    const maybeResponse = (error as { response?: { data?: { message?: unknown } } }).response
    const serverMessage = maybeResponse?.data?.message
    if (typeof serverMessage === 'string' && serverMessage.trim()) {
      return serverMessage.trim()
    }
    const message = (error as { message?: unknown }).message
    if (typeof message === 'string' && message.trim()) {
      if (message === 'Network Error') return '网络连接异常，请稍后重试部署'
      if (message.includes('timeout')) return '部署请求超时，请稍后重试'
      return message.trim()
    }
  }
  return '部署请求未完成，请稍后重试'
}
