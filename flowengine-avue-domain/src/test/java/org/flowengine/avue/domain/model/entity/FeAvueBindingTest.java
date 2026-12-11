package org.flowengine.avue.domain.model.entity;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 数据来源绑定实体单元测试：绑定判定与 crud 行为判定的口径单点。
 */
@Tag("dev")
@Tag("local")
class FeAvueBindingTest {

    @Test
    void 绑定判定_空白与none视为未绑定() {
        assertFalse(new FeAvueBinding().isBound());
        assertFalse(new FeAvueBinding().setBindType("").isBound());
        assertFalse(new FeAvueBinding().setBindType("  ").isBound());
        assertFalse(new FeAvueBinding().setBindType("none").isBound());
    }

    @Test
    void 绑定判定_form与flow_step视为已绑定() {
        assertTrue(new FeAvueBinding().setBindType("form").isBound());
        assertTrue(new FeAvueBinding().setBindType("flow_step").isBound());
    }

    @Test
    void crud判定_仅小写crud为真() {
        assertTrue(new FeAvueBinding().setAddBehavior("crud").isCrudBehavior());
        assertFalse(new FeAvueBinding().isCrudBehavior());
        assertFalse(new FeAvueBinding().setAddBehavior("freeflow").isCrudBehavior());
        assertFalse(new FeAvueBinding().setAddBehavior("process").isCrudBehavior());
        // 大小写敏感：与原 "crud".equals 口径一致
        assertFalse(new FeAvueBinding().setAddBehavior("CRUD").isCrudBehavior());
    }
}