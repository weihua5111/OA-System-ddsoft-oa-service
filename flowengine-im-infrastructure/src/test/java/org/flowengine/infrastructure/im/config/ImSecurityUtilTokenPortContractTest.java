package org.flowengine.infrastructure.im.config;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 第二十波 im9：ImSecurityUtil 新增端口方法的契约测试。
 *
 * <p>{@code authenticate} / {@code runWithToken} / {@code callWithToken} 为
 * {@code ImSaTokenBinder} 三个静态入口的同义转发（真源不动）。本测试只锁「空 token」
 * 这一条不触碰 Sa-Token 上下文的分支——它决定应用层改注入端口后握手/上行链路的行为逐字不变：
 * 空 token 鉴权返回 null、空 token 时动作仍直接执行、空动作返回 null。</p>
 */
@Tag("dev")
@Tag("local")
class ImSecurityUtilTokenPortContractTest {

    private ImSecurityUtil securityUtil;

    @BeforeEach
    void setUp() {
        securityUtil = new ImSecurityUtil();
    }

    @Test
    void 空token鉴权返回空且不抛异常() {
        assertNull(securityUtil.authenticate(null, "1"));
        assertNull(securityUtil.authenticate("   ", "1"));
    }

    @Test
    void 空token时动作仍直接执行() {
        AtomicBoolean ran = new AtomicBoolean(false);
        securityUtil.runWithToken(null, () -> ran.set(true));
        assertTrue(ran.get());

        securityUtil.runWithToken("  ", () -> ran.set(false));
        assertFalse(ran.get());
    }

    @Test
    void 空token时有返回值入口原样透传结果() {
        assertEquals("ok", securityUtil.callWithToken(null, () -> "ok"));
        assertNull(securityUtil.callWithToken("t", null));
        securityUtil.runWithToken("t", null);
    }
}
