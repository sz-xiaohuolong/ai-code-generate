package com.xhl.aicodegenerate.service;

import com.xhl.aicodegenerate.exception.BusinessException;
import com.xhl.aicodegenerate.model.dto.chat.ChatHistoryQueryRequest;
import com.xhl.aicodegenerate.service.impl.ChatHistoryServiceImpl;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

class ChatHistoryCursorTest {
    private final ChatHistoryServiceImpl service = new ChatHistoryServiceImpl();

    @Test void sameTimeCursorUsesIdInsideGroupedApplicationCondition() {
        var request = request();
        request.setLastId(9007199254740993L);
        String sql = service.getQueryWrapper(request).from("chat_history").toSQL();
        assertTrue(sql.contains("9007199254740993"), sql);
        assertTrue(sql.contains(" OR "), sql);
        assertTrue(sql.contains(" AND ("), "时间与主键游标必须整体限定在当前应用：" + sql);
        assertTrue(sql.contains("createTime") && sql.contains("id") && sql.contains("appId"), sql);
    }

    @Test void oldTimeOnlyRequestsKeepTheirQueryAndInvalidIdsAreRejected() {
        var request = request();
        String sql = service.getQueryWrapper(request).from("chat_history").toSQL();
        assertFalse(sql.contains(" OR "), sql);
        request.setLastId(0L);
        assertThrows(BusinessException.class, () -> service.getQueryWrapper(request));
        request.setLastId(10L); request.setLastCreateTime(null);
        assertThrows(BusinessException.class, () -> service.getQueryWrapper(request));
    }

    private ChatHistoryQueryRequest request() {
        var request = new ChatHistoryQueryRequest();
        request.setAppId(41L);
        request.setLastCreateTime(LocalDateTime.of(2026, 12, 7, 10, 0));
        return request;
    }
}
