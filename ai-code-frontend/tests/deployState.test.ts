import test from 'node:test'
import assert from 'node:assert/strict'
import {
  beginDeploy,
  createDeployState,
  extractDeployErrorMessage,
  finishDeployError,
  finishDeploySuccess,
  resolveDeployedWorkUrl,
} from '../src/utils/deployState.ts'

test('初始化部署状态区分未部署与已有线上地址', () => {
  const idle = createDeployState()
  assert.deepEqual(idle, { status: 'idle', deployedUrl: '', errorMessage: '' })

  const deployed = createDeployState('http://localhost/demo/')
  assert.deepEqual(deployed, {
    status: 'success',
    deployedUrl: 'http://localhost/demo/',
    errorMessage: '',
  })
})

test('部署进行中阻止重复触发，完成后支持再次部署', () => {
  const first = beginDeploy(createDeployState())
  assert.ok(first)
  assert.equal(first.status, 'deploying')
  assert.equal(beginDeploy(first), null)

  const succeeded = finishDeploySuccess('http://localhost/work-1/')
  assert.equal(succeeded.status, 'success')
  assert.equal(succeeded.deployedUrl, 'http://localhost/work-1/')
  assert.equal(succeeded.errorMessage, '')

  const redeploy = beginDeploy(succeeded)
  assert.ok(redeploy)
  assert.equal(redeploy.status, 'deploying')
  assert.equal(redeploy.deployedUrl, 'http://localhost/work-1/')
})

test('部署失败保留已有线上地址并支持重试清除错误', () => {
  const failed = finishDeployError('http://localhost/work-1/', '构建目录不存在')
  assert.deepEqual(failed, {
    status: 'error',
    deployedUrl: 'http://localhost/work-1/',
    errorMessage: '构建目录不存在',
  })

  const fallback = finishDeployError('', '   ')
  assert.equal(fallback.errorMessage, '部署失败，请检查服务状态后重试')

  const retry = beginDeploy(failed)
  assert.ok(retry)
  assert.equal(retry.status, 'deploying')
  assert.equal(retry.errorMessage, '')
  assert.equal(retry.deployedUrl, 'http://localhost/work-1/')
})

test('异常消息提取覆盖服务端错误、网络断线和超时', () => {
  assert.equal(
    extractDeployErrorMessage({ response: { data: { message: '应用无权部署' } } }),
    '应用无权部署',
  )
  assert.equal(
    extractDeployErrorMessage(new Error('Network Error')),
    '网络连接异常，请稍后重试部署',
  )
  assert.equal(
    extractDeployErrorMessage(new Error('timeout of 60000ms exceeded')),
    '部署请求超时，请稍后重试',
  )
  assert.equal(extractDeployErrorMessage(null), '部署请求未完成，请稍后重试')
})

test('路由切换或详情不匹配时不回退显示旧应用的部署地址', () => {
  const buildUrl = (key?: string) => (key ? `http://localhost/${key}/` : '')
  const idle = createDeployState()
  assert.equal(
    resolveDeployedWorkUrl(idle, { id: 'A', deployKey: 'existing-work' }, 'B', buildUrl),
    '',
  )
  assert.equal(resolveDeployedWorkUrl(idle, {}, 'B', buildUrl), '')
  assert.equal(
    resolveDeployedWorkUrl(idle, { id: 'B', deployKey: 'existing-work' }, 'B', buildUrl),
    'http://localhost/existing-work/',
  )
  assert.equal(
    resolveDeployedWorkUrl(
      finishDeploySuccess('http://localhost/work-2/'),
      { id: 'B', deployKey: 'existing-work' },
      'B',
      buildUrl,
    ),
    'http://localhost/work-2/',
  )
})
