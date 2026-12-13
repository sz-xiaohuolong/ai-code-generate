import test from 'node:test'
import assert from 'node:assert/strict'
import { renderMessageMarkdown } from '../src/utils/messageMarkdown.ts'

test('消息保留标题、链接、换行和代码高亮', () => {
  const html = renderMessageMarkdown('# 生成结果\n\n第一行\n第二行\n\nhttps://example.com\n\n```html\n<div>源码</div>\n```')
  assert.match(html, /<h1>生成结果<\/h1>/)
  assert.match(html, /第一行<br>\n第二行/)
  assert.match(html, /href="https:\/\/example.com"/)
  assert.match(html, /class="hljs"/)
  assert.match(html, /&lt;/)
  assert.doesNotMatch(html, /<div>源码<\/div>/)
})

test('空消息和未知代码语言仍能展示', () => {
  assert.equal(renderMessageMarkdown(''), '')
  assert.match(renderMessageMarkdown('```unknown-language\n文字\n```'), /文字/)
})
