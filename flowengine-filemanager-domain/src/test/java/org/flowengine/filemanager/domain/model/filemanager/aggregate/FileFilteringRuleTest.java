package org.flowengine.filemanager.domain.model.filemanager.aggregate;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

/**
 * FileFilteringRule 纯数据聚合行为锁定测试（规则体 JSON 原样透传，不在领域层解析）。
 */
@Tag("dev")
@Tag("local")
class FileFilteringRuleTest {

    @Test
    void builder与setter_全字段往返() {
        LocalDateTime t = LocalDateTime.of(2026, 1, 1, 0, 0);
        FileFilteringRule r = FileFilteringRule.builder()
                .id(1L).fileId(2L).ruleName("白名单").ruleType("1")
                .supportObjId("u1").supportObjType("1").filteringRule("{\"k\":1}")
                .priority(3).enabled("1")
                .createBy("cb").createTime(t).updateBy("ub").updateTime(t).delFlag("0")
                .build();
        assertEquals(1L, r.getId());
        assertEquals(2L, r.getFileId());
        assertEquals("白名单", r.getRuleName());
        assertEquals("1", r.getRuleType());
        assertEquals("u1", r.getSupportObjId());
        assertEquals("1", r.getSupportObjType());
        assertEquals("{\"k\":1}", r.getFilteringRule()); // JSON 原样透传不解析
        assertEquals(3, r.getPriority());
        assertEquals("1", r.getEnabled());
        assertEquals("cb", r.getCreateBy());
        assertEquals(t, r.getCreateTime());
        assertEquals("ub", r.getUpdateBy());
        assertEquals(t, r.getUpdateTime());
        assertEquals("0", r.getDelFlag());
        r.setEnabled("0");
        assertEquals("0", r.getEnabled());
    }

    @Test
    void 默认值_fileId为null表示全局规则() {
        FileFilteringRule r = new FileFilteringRule();
        assertNull(r.getFileId()); // 口径：fileId 为空即全局规则
        assertNull(r.getEnabled());
        assertNull(r.getFilteringRule());
        // 现状：本聚合无 tenantCode 字段（与其他聚合不同）
        FileFilteringRule built = FileFilteringRule.builder().build();
        assertNull(built.getId());
    }

    @Test
    void equals与hashCode_Lombok全字段口径() {
        FileFilteringRule a = FileFilteringRule.builder().id(1L).ruleName("n").build();
        FileFilteringRule b = FileFilteringRule.builder().id(1L).ruleName("n").build();
        FileFilteringRule c = FileFilteringRule.builder().id(1L).ruleName("m").build();
        assertEquals(a, b);
        assertEquals(a.hashCode(), b.hashCode());
        assertNotEquals(a, c);
        assertTrue(a.toString().contains("ruleName=n"));
    }
}