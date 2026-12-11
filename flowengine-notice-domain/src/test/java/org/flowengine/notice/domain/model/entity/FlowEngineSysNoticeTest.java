package org.flowengine.notice.domain.model.entity;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 20261212-chenweihua
 * 站内信实体规则测试：落库构建的 valueOf 缺键语义、已读补丁、
 * 推送/IM 两套收件人判据的口径差异、IM 标题缺省。
 */
@Tag("dev")
class FlowEngineSysNoticeTest {

    private Map<String, Object> fullMsg() {
        Map<String, Object> msg = new HashMap<>();
        msg.put("toUserId", "1001");
        msg.put("content", "内容");
        msg.put("moduleCode", "201");
        msg.put("functionCode", "211");
        msg.put("contentUrl", "/pc");
        msg.put("appContentUrl", "/app");
        return msg;
    }

    @Test
    void 构建全字段映射与缺省标记() {
        FlowEngineSysNotice n = FlowEngineSysNotice.fromMessage(fullMsg(), "9001");
        assertEquals("9001", n.getUserId());
        assertEquals("1001", n.getToUserId());
        assertEquals("内容", n.getContent());
        assertEquals("201", n.getModuleCode());
        assertEquals("211", n.getFunctionCode());
        assertEquals("0", n.getReadFlag());
        assertEquals("/pc", n.getContentUrl());
        assertEquals("/app", n.getAppContentUrl());
        assertEquals("9001", n.getCreateBy());
        assertEquals("0", n.getDelFlag());
        assertNotNull(n.getCreateTime());
        assertNull(n.getId());
        assertNull(n.getReadDate());
    }

    @Test
    void 构建缺键落字符串null而非空值() {
        FlowEngineSysNotice n = FlowEngineSysNotice.fromMessage(new HashMap<>(), "9001");
        assertEquals("null", n.getToUserId());
        assertEquals("null", n.getContent());
        assertEquals("null", n.getModuleCode());
        assertEquals("null", n.getFunctionCode());
        assertEquals("null", n.getContentUrl());
        assertEquals("null", n.getAppContentUrl());
    }

    @Test
    void 构建非字符串值按valueOf转串() {
        Map<String, Object> msg = fullMsg();
        msg.put("toUserId", 1001L);
        msg.put("content", 42);
        FlowEngineSysNotice n = FlowEngineSysNotice.fromMessage(msg, "9001");
        assertEquals("1001", n.getToUserId());
        assertEquals("42", n.getContent());
    }

    @Test
    void 已读补丁只写两字段() {
        FlowEngineSysNotice n = new FlowEngineSysNotice();
        n.setId(5L);
        n.markRead();
        assertEquals("1", n.getReadFlag());
        assertNotNull(n.getReadDate());
        assertNull(n.getContent());
        assertNull(n.getUpdateBy());
        assertNull(n.getUpdateTime());
        assertNull(n.getDelFlag());
    }

    @Test
    void 推送收件人判据_空白串与null串仍放行() {
        assertFalse(new FlowEngineSysNotice().setToUserId(null).hasPushRecipient());
        assertFalse(new FlowEngineSysNotice().setToUserId("").hasPushRecipient());
        // 与 IM 判据刻意不同：空白/"null" 进入推送后由 Long.valueOf 拦截
        assertTrue(new FlowEngineSysNotice().setToUserId(" ").hasPushRecipient());
        assertTrue(new FlowEngineSysNotice().setToUserId("null").hasPushRecipient());
        assertTrue(new FlowEngineSysNotice().setToUserId("1001").hasPushRecipient());
    }

    @Test
    void IM收件人判据_拦空白与null串() {
        assertFalse(new FlowEngineSysNotice().setToUserId(null).hasImRecipient());
        assertFalse(new FlowEngineSysNotice().setToUserId("").hasImRecipient());
        assertFalse(new FlowEngineSysNotice().setToUserId(" ").hasImRecipient());
        assertFalse(new FlowEngineSysNotice().setToUserId("null").hasImRecipient());
        assertTrue(new FlowEngineSysNotice().setToUserId("1001").hasImRecipient());
    }

    @Test
    void IM标题缺省系统通知() {
        assertEquals("系统通知", FlowEngineSysNotice.resolveImTitle(null));
        assertEquals("系统通知", FlowEngineSysNotice.resolveImTitle(new HashMap<>()));
        Map<String, Object> msg = new HashMap<>();
        msg.put("title", null);
        assertEquals("系统通知", FlowEngineSysNotice.resolveImTitle(msg));
    }

    @Test
    void IM标题显式值原样转串() {
        Map<String, Object> msg = new HashMap<>();
        msg.put("title", "标题");
        assertEquals("标题", FlowEngineSysNotice.resolveImTitle(msg));
        msg.put("title", "");
        assertEquals("", FlowEngineSysNotice.resolveImTitle(msg));
        msg.put("title", 123);
        assertEquals("123", FlowEngineSysNotice.resolveImTitle(msg));
    }
}