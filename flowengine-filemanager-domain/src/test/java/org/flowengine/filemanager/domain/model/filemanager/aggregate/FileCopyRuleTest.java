package org.flowengine.filemanager.domain.model.filemanager.aggregate;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

/**
 * FileCopyRule 纯数据聚合行为锁定测试。
 */
@Tag("dev")
@Tag("local")
class FileCopyRuleTest {

    @Test
    void builder与setter_全字段往返() {
        LocalDateTime t = LocalDateTime.of(2026, 1, 1, 0, 0);
        FileCopyRule r = FileCopyRule.builder()
                .id(1L).ruleName("规则").ruleType("auto").copyMode("move")
                .targetLibraryId(2L).targetFolderId(3L).retainDays(30)
                .autoDeleteOldVersion("1").status("1").priority(5).description("d")
                .createBy("cb").createTime(t).updateBy("ub").updateTime(t)
                .delFlag("0").tenantCode("t1")
                .build();
        assertEquals(1L, r.getId());
        assertEquals("规则", r.getRuleName());
        assertEquals("auto", r.getRuleType());
        assertEquals("move", r.getCopyMode());
        assertEquals(2L, r.getTargetLibraryId());
        assertEquals(3L, r.getTargetFolderId());
        assertEquals(30, r.getRetainDays());
        assertEquals("1", r.getAutoDeleteOldVersion());
        assertEquals("1", r.getStatus());
        assertEquals(5, r.getPriority());
        assertEquals("d", r.getDescription());
        assertEquals("cb", r.getCreateBy());
        assertEquals(t, r.getCreateTime());
        assertEquals("ub", r.getUpdateBy());
        assertEquals(t, r.getUpdateTime());
        assertEquals("0", r.getDelFlag());
        assertEquals("t1", r.getTenantCode());
        r.setRetainDays(60);
        assertEquals(60, r.getRetainDays());
    }

    @Test
    void 无参构造器_默认值全null() {
        FileCopyRule r = new FileCopyRule();
        assertNull(r.getId());
        assertNull(r.getRetainDays());
        assertNull(r.getPriority());
        assertNull(r.getStatus());
    }

    @Test
    void equals与hashCode_Lombok全字段口径() {
        FileCopyRule a = FileCopyRule.builder().id(1L).ruleName("n").build();
        FileCopyRule b = FileCopyRule.builder().id(1L).ruleName("n").build();
        FileCopyRule c = FileCopyRule.builder().id(1L).ruleName("m").build();
        assertEquals(a, b);
        assertEquals(a.hashCode(), b.hashCode());
        assertNotEquals(a, c);
        assertTrue(a.toString().contains("ruleName=n"));
    }
}