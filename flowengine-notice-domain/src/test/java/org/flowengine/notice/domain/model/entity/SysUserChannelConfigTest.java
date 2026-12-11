package org.flowengine.notice.domain.model.entity;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 20261212-chenweihua
 * 渠道开关判定真值表：「没配」不等于「关了」——缺键与 null 都按开启，
 * 只有显式 false 才关。原先三处同构实现收进本实体单一真源。
 */
@Tag("dev")
class SysUserChannelConfigTest {

    @Test
    void 缺键按开启处理() {
        assertTrue(SysUserChannelConfig.isOn(new HashMap<>(), "im"));
        assertTrue(SysUserChannelConfig.isOn(Map.of("msg", true), "im"));
    }

    @Test
    void null值按开启处理() {
        Map<String, Boolean> sw = new HashMap<>();
        sw.put("im", null);
        assertTrue(SysUserChannelConfig.isOn(sw, "im"));
    }

    @Test
    void 显式true为开() {
        assertTrue(SysUserChannelConfig.isOn(Map.of("im", true), "im"));
    }

    @Test
    void 显式false为关() {
        assertFalse(SysUserChannelConfig.isOn(Map.of("im", false), "im"));
        assertFalse(SysUserChannelConfig.isOn(Map.of("msg", false, "im", true), "msg"));
    }
}