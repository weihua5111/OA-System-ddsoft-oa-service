package org.flowengine.okr.domain.entity;

import org.flowengine.common.core.exception.ServiceException;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 通用关联实体的领域规则测试。
 *
 * <p>锁住类型白名单 + 归一化（唯一索引建在字符串列上，大小写不归一就拦不住重复关联）、
 * 端点完整性与自关联拦截。异常文案与搬迁前逐字一致。
 */
@Tag("dev")
class FeOkrRelationTest {

    private FeOkrRelation relation() {
        return new FeOkrRelation()
                .setSourceType("objective").setSourceId(1L)
                .setTargetType("task").setTargetId(100L);
    }

    // ---------- requireSourceType / requireTargetType ----------

    @Test
    void 源类型白名单校验并归一化小写() {
        assertEquals("objective", FeOkrRelation.requireSourceType("objective"));
        assertEquals("objective", FeOkrRelation.requireSourceType("Objective"),
                "大小写不归一，唯一索引会把两种 casing 当成两条记录");
        assertEquals("key_result", FeOkrRelation.requireSourceType("KEY_RESULT"));
        assertEquals("关联源类型不支持：project，仅支持 objective(目标) / key_result(关键结果)",
                assertThrows(ServiceException.class,
                        () -> FeOkrRelation.requireSourceType("project")).getMessage());
    }

    @Test
    void 目标类型白名单校验并归一化小写() {
        assertEquals("task", FeOkrRelation.requireTargetType("task"));
        assertEquals("project", FeOkrRelation.requireTargetType("Project"));
        assertEquals("flow_instance", FeOkrRelation.requireTargetType("FLOW_INSTANCE"));
        assertEquals("关联目标类型不支持：user，仅支持 task / project / schedule / flow_instance / contract / customer / objective / key_result",
                assertThrows(ServiceException.class,
                        () -> FeOkrRelation.requireTargetType("user")).getMessage());
    }

    // ---------- isOkrTarget ----------

    @Test
    void 只有目标与关键结果算OKR对象() {
        assertTrue(FeOkrRelation.isOkrTarget("objective"));
        assertTrue(FeOkrRelation.isOkrTarget("key_result"));
        assertFalse(FeOkrRelation.isOkrTarget("task"));
        assertFalse(FeOkrRelation.isOkrTarget("project"));
        assertFalse(FeOkrRelation.isOkrTarget(null));
    }

    // ---------- requireEndpoints ----------

    @Test
    void 两端id必填() {
        assertEquals("关联的源对象与目标对象 id 不能为空",
                assertThrows(ServiceException.class,
                        () -> relation().setSourceId(null).requireEndpoints()).getMessage());
        assertEquals("关联的源对象与目标对象 id 不能为空",
                assertThrows(ServiceException.class,
                        () -> relation().setTargetId(null).requireEndpoints()).getMessage());
    }

    @Test
    void 同类型同id是自关联必须拦截() {
        assertEquals("不能与自身建立关联",
                assertThrows(ServiceException.class,
                        () -> relation().setTargetType("objective").setTargetId(1L).requireEndpoints()).getMessage());
    }

    @Test
    void 不同类型同id或同类型不同id都合法() {
        assertDoesNotThrow(() -> relation().requireEndpoints(), "objective#1 → task#100 合法");
        assertDoesNotThrow(() -> relation().setTargetType("objective").setTargetId(2L).requireEndpoints(),
                "目标挂另一个目标合法");
        assertDoesNotThrow(() -> relation().setTargetType("objective").requireEndpoints(),
                "类型不同则同 id 不是自关联");
    }
}