import test from 'node:test'
import assert from 'node:assert/strict'
import { oldestHistoryCursor } from '../src/utils/chatHistoryCursor.ts'

test('分页使用最早时间及最小主键，保持雪花主键精度并忽略临时消息', () => {
  const older = { id: '9007199254740993', createTime: '2026-12-07T10:00:00' }
  const reordered = { id: '9007199254740994', createTime: older.createTime }
  assert.equal(oldestHistoryCursor([
    reordered, { id: '1', createTime: '2026-12-07T10:00:01' }, {}, older,
  ]), older)
})

test('旧数据没有主键时保留时间游标，空历史没有游标', () => {
  assert.equal(oldestHistoryCursor([]), undefined)
  assert.equal(oldestHistoryCursor([{ createTime: '无效时间' }]), undefined)
  const record = { createTime: '2026-12-07T10:00:00' }
  assert.equal(oldestHistoryCursor([record]), record)
})
