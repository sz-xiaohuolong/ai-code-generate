import type { GenerationTask } from './generationTask'

export type KnowledgeRequest = { prompt: string; id: string; useKnowledge: boolean }

export const readKnowledgeRequest = (raw: string | null): KnowledgeRequest | undefined => {
  try {
    const value = JSON.parse(raw || 'null')
    if (!value || typeof value.prompt !== 'string' || typeof value.id !== 'string' || !value.id) return undefined
    return { prompt: value.prompt, id: value.id, useKnowledge: value.useKnowledge === true }
  } catch { return undefined }
}

export const nextKnowledgeRequest = (pending: KnowledgeRequest | undefined, prompt: string, useKnowledge: boolean, id: string): KnowledgeRequest =>
  pending?.prompt === prompt && pending.useKnowledge === useKnowledge ? pending : { prompt, id, useKnowledge }

// 只用于首页到新应用的首次导航；刷新、重新进入和切换应用不恢复开关偏好。
let first: { appId: string; useKnowledge: boolean } | undefined
export const rememberFirstKnowledgeRequest = (appId: string, useKnowledge: boolean) => { first = { appId, useKnowledge } }
export const takeFirstKnowledgeRequest = (appId: string): boolean | undefined => {
  if (first?.appId !== appId) return undefined
  const value = first.useKnowledge
  first = undefined
  return value
}

const pending = new Map<string, KnowledgeRequest>()
const memoryOnly = new Set<string>()
export const readPendingGeneration = (appId: string): KnowledgeRequest | undefined => {
  try {
    const stored = readKnowledgeRequest(localStorage.getItem(`generation:pending:${appId}`))
    if (stored) {
      pending.set(appId, stored)
      memoryOnly.delete(appId)
    } else if (!memoryOnly.has(appId)) pending.delete(appId)
  } catch { /* 存储不可读时沿用当前页面的请求。 */ }
  const value = pending.get(appId)
  return value ? { ...value } : undefined
}

export const savePendingGeneration = (appId: string, request: KnowledgeRequest): void => {
  pending.set(appId, { ...request })
  try {
    localStorage.setItem(`generation:pending:${appId}`, JSON.stringify(request))
    memoryOnly.delete(appId)
  }
  catch {
    memoryOnly.add(appId)
    // 当前页面保留稳定 ID；存储恢复后不要重新读取被新意图替代的旧请求。
    try { localStorage.removeItem(`generation:pending:${appId}`) } catch { /* 存储被浏览器禁用。 */ }
  }
}

export const clearPendingGeneration = (appId: string, requestId: string): void => {
  if (readPendingGeneration(appId)?.id !== requestId) return
  pending.delete(appId)
  memoryOnly.delete(appId)
  try {
    const stored = readKnowledgeRequest(localStorage.getItem(`generation:pending:${appId}`))
    if (stored?.id === requestId) localStorage.removeItem(`generation:pending:${appId}`)
  } catch { /* 当前页面状态已清除；不可写存储不阻断生成。 */ }
}

type InitialResult = { task: GenerationTask } | { error: unknown }
type InitialGeneration = { submission: KnowledgeRequest; result: Promise<InitialResult> }
let initial: (InitialGeneration & { appId: string }) | undefined

export const rememberInitialGeneration = (appId: string, submission: KnowledgeRequest, request: Promise<GenerationTask>): void => {
  initial = { appId, submission: { ...submission }, result: request.then(task => ({ task }), error => ({ error })) }
}

export const readInitialGeneration = (appId: string): InitialGeneration | undefined => {
  if (initial?.appId !== appId) return undefined
  return initial
}

export const clearInitialGeneration = (appId: string, requestId: string): void => {
  if (initial?.appId === appId && initial.submission.id === requestId) initial = undefined
}
