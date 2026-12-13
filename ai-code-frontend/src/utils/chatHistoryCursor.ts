type HistoryRecord = { id?: string | number; createTime?: string }

/** 展示可能重排工具消息；分页必须按数据库的时间和主键顺序定位。 */
export const oldestHistoryCursor = (records: readonly HistoryRecord[]): HistoryRecord | undefined => {
  let oldest: HistoryRecord | undefined
  let oldestTime = Infinity
  for (const record of records) {
    const time = record.createTime ? Date.parse(record.createTime) : NaN
    if (!Number.isFinite(time)) continue
    if (time < oldestTime || (time === oldestTime && record.id != null && oldest?.id != null
      && BigInt(record.id) < BigInt(oldest.id))) {
      oldest = record
      oldestTime = time
    }
  }
  return oldest
}
