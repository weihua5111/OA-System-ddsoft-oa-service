package org.flowengine.infrastructure.im.config;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 第二十波 im9：ImWebTransportSessionRegistry 端口方法契约测试。
 *
 * <p>锁定 {@code dropAllSessions(userId)} 与应用层改造前直调的
 * {@code unregister(userId, null)} 逐字等价（清空该用户全部会话、总数回落、
 * 断连回调只在确有会话被移除时触发一次）。</p>
 */
@Tag("dev")
@Tag("local")
class ImWebTransportSessionRegistryPortContractTest {

    private ImWebTransportSessionRegistry registry;

    @BeforeEach
    void setUp() {
        registry = new ImWebTransportSessionRegistry();
    }

    @Test
    void 清空全部会话后在线判据与计数回落() {
        List<String> disconnected = new ArrayList<>();
        registry.setOnDisconnect(disconnected::add);
        registry.register("u1", json -> true);
        registry.register("u1", json -> true);
        registry.register("u2", json -> true);
        assertEquals(3, registry.onlineCount());

        registry.dropAllSessions("u1");

        assertFalse(registry.isOnline("u1"));
        assertTrue(registry.isOnline("u2"));
        assertEquals(1, registry.onlineCount());
        assertEquals(List.of("u1"), disconnected);
        assertFalse(registry.send("u1", "{}"));
    }

    @Test
    void 空用户与不存在用户均为无副作用() {
        List<String> disconnected = new ArrayList<>();
        registry.setOnDisconnect(disconnected::add);

        registry.dropAllSessions(null);
        registry.dropAllSessions("ghost");

        assertEquals(List.of(), disconnected);
        assertEquals(0, registry.onlineCount());
    }
}
