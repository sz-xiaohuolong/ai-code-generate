import test from 'node:test'
import assert from 'node:assert/strict'
import * as requests from '../src/utils/knowledgeRequest.ts'
import type { KnowledgeRequest } from '../src/utils/knowledgeRequest.ts'
import type { GenerationTask } from '../src/utils/generationTask.ts'

type Initial = { submission: KnowledgeRequest; result: Promise<{ task: GenerationTask } | { error: unknown }> }
type SubmissionApi = {
  savePendingGeneration(appId: string, request: KnowledgeRequest): void
  readPendingGeneration(appId: string): KnowledgeRequest | undefined
  clearPendingGeneration(appId: string, requestId: string): void
  rememberInitialGeneration(appId: string, request: KnowledgeRequest, result: Promise<GenerationTask>): void
  readInitialGeneration(appId: string): Initial | undefined
  clearInitialGeneration(appId: string, requestId: string): void
}
const api = () => {
  const value = requests as unknown as SubmissionApi
  for (const name of ['savePendingGeneration', 'readPendingGeneration', 'clearPendingGeneration', 'rememberInitialGeneration', 'readInitialGeneration', 'clearInitialGeneration']) {
    assert.equal(typeof Reflect.get(value, name), 'function', `尚未实现 ${name}`)
  }
  return value
}
const submission = (id: string): KnowledgeRequest => ({ prompt: '生成订单应用', id, useKnowledge: true })
const task = { id: 'task-id' } as GenerationTask

function storage() {
  const original = Object.getOwnPropertyDescriptor(globalThis, 'localStorage')
  const values = new Map<string, string>()
  const mode = { blocked: false, full: false }
  Object.defineProperty(globalThis, 'localStorage', { configurable: true, value: {
    getItem(key: string) { if (mode.blocked) throw new Error('存储被禁用'); return values.get(key) ?? null },
    setItem(key: string, value: string) { if (mode.blocked || mode.full) throw new Error('存储不可写'); values.set(key, value) },
    removeItem(key: string) { if (mode.blocked) throw new Error('存储被禁用'); values.delete(key) },
  } })
  return { values, mode, restore() {
    if (original) Object.defineProperty(globalThis, 'localStorage', original)
    else Reflect.deleteProperty(globalThis, 'localStorage')
  } }
}

test('待确认请求保留稳定 ID 和知识选择，旧响应不能清除新意图', () => {
  const source = storage()
  try {
    const methods = api()
    methods.savePendingGeneration('stable', submission('one'))
    assert.deepEqual(methods.readPendingGeneration('stable'), submission('one'))
    methods.savePendingGeneration('stable', submission('two'))
    methods.clearPendingGeneration('stable', 'one')
    assert.equal(methods.readPendingGeneration('stable')?.id, 'two')
    methods.clearPendingGeneration('stable', 'two')
    assert.equal(methods.readPendingGeneration('stable'), undefined)
  } finally { source.restore() }
})

test('浏览器禁用存储或空间不足时，当前页面仍能使用同一请求重试', () => {
  const source = storage()
  try {
    const methods = api()
    source.mode.blocked = true
    methods.savePendingGeneration('blocked', submission('known-id'))
    assert.deepEqual(methods.readPendingGeneration('blocked'), submission('known-id'))
    methods.clearPendingGeneration('blocked', 'known-id')
    assert.equal(methods.readPendingGeneration('blocked'), undefined)
    source.mode.blocked = false
    source.values.set('generation:pending:quota', JSON.stringify(submission('old')))
    source.mode.full = true
    methods.savePendingGeneration('quota', submission('new'))
    assert.equal(methods.readPendingGeneration('quota')?.id, 'new')
    methods.clearPendingGeneration('quota', 'new')
  } finally { source.restore() }
})

test('首页结果按应用保留到实际处理，旧页面不能清除新提交', async () => {
  const methods = api()
  const request = submission('first')
  methods.rememberInitialGeneration('app-one', request, Promise.resolve(task))
  request.useKnowledge = false
  assert.equal(methods.readInitialGeneration('other'), undefined)
  const initial = methods.readInitialGeneration('app-one')!
  assert.equal(initial.submission.useKnowledge, true)
  assert.deepEqual(await initial.result, { task })
  assert.equal(methods.readInitialGeneration('app-one'), initial)
  methods.rememberInitialGeneration('app-one', submission('second'), Promise.resolve(task))
  methods.clearInitialGeneration('app-one', 'first')
  assert.equal(methods.readInitialGeneration('app-one')?.submission.id, 'second')
  methods.clearInitialGeneration('app-one', 'second')
  assert.equal(methods.readInitialGeneration('app-one'), undefined)
})

test('首页先接住失败结果，交给工作台展示而不产生未处理的拒绝', async () => {
  const methods = api()
  const error = new Error('受控请求失败')
  methods.rememberInitialGeneration('error-app', submission('failure'), Promise.reject(error))
  const initial = methods.readInitialGeneration('error-app')!
  assert.deepEqual(await initial.result, { error })
})

test('共享存储的新请求和删除会覆盖其他标签页的旧内存', () => {
  const source = storage()
  try {
    const methods = requests
    methods.savePendingGeneration('shared', submission('old-tab'))
    source.values.set('generation:pending:shared', JSON.stringify(submission('new-tab')))
    assert.equal(methods.readPendingGeneration('shared')?.id, 'new-tab')
    methods.clearPendingGeneration('shared', 'old-tab')
    assert.equal(methods.readPendingGeneration('shared')?.id, 'new-tab')
    source.values.delete('generation:pending:shared')
    assert.equal(methods.readPendingGeneration('shared'), undefined)
  } finally { source.restore() }
})
