package com.xhl.aicodegenerate.service;

import com.xhl.aicodegenerate.model.dto.chat.ChatHistoryQueryRequest;
import com.xhl.aicodegenerate.service.impl.ChatHistoryServiceImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** 只使用显式指定的临时测试实例，执行实际生成的分页 SQL。 */
@EnabledIfSystemProperty(named = "engineering.test.mysql.url", matches = ".+")
class ChatHistoryPagingIntegrationTest {
    @Test void sameSecondMessagesAreCompleteAndNeverIncludeAnotherApplication() {
        String url = System.getProperty("engineering.test.mysql.url");
        assertTrue(url.matches("jdbc:mysql://127\\.0\\.0\\.1:[0-9]+/engineering_hardening_test(\\?.*)?"));
        var jdbc = new JdbcTemplate(new DriverManagerDataSource(url, "root", ""));
        jdbc.execute("DROP TABLE IF EXISTS chat_history");
        jdbc.execute("CREATE TABLE chat_history(id BIGINT PRIMARY KEY,appId BIGINT NOT NULL,createTime DATETIME NOT NULL)");
        LocalDateTime at = LocalDateTime.of(2026, 12, 7, 10, 0);
        for (long id = 1; id <= 13; id++) jdbc.update("INSERT INTO chat_history VALUES(?,?,?)", id, 41L, at);
        jdbc.update("INSERT INTO chat_history VALUES(?,?,?)", 99L, 42L, at);
        var service = new ChatHistoryServiceImpl();
        var request = new ChatHistoryQueryRequest(); request.setAppId(41L);
        List<Long> found = new ArrayList<>();
        while (true) {
            String sql = service.getQueryWrapper(request).select("id").from("chat_history")
                    .orderBy("createTime", false).orderBy("id", false).limit(10).toSQL();
            List<Long> page = jdbc.queryForList(sql, Long.class);
            if (page.isEmpty()) break;
            found.addAll(page);
            request.setLastCreateTime(at); request.setLastId(page.getLast());
            assertTrue(found.size() <= 13, "分页不能循环返回同一批消息");
        }
        assertEquals(List.of(13L,12L,11L,10L,9L,8L,7L,6L,5L,4L,3L,2L,1L), found);
    }
}
