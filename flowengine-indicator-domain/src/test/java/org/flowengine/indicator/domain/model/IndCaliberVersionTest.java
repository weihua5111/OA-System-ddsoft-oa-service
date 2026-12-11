package org.flowengine.indicator.domain.model;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * 口径版本递增规则测试。
 *
 * <p>nextVersion 原先写在 IndicatorWriteService，收进 IndCaliberVersion 后
 * 锁住「v1.N → v1.(N+1)，无历史或格式不符从 v1.0 起」的既有口径。
 */
@Tag("dev")
class IndCaliberVersionTest {

    @Test
    void 无历史从v1点0起() {
        assertEquals("v1.0", IndCaliberVersion.nextVersion(null));
        assertEquals("v1.0", IndCaliberVersion.nextVersion(""));
        assertEquals("v1.0", IndCaliberVersion.nextVersion("   "));
    }

    @Test
    void 格式不符从v1点0起() {
        assertEquals("v1.0", IndCaliberVersion.nextVersion("1.0"));
        assertEquals("v1.0", IndCaliberVersion.nextVersion("v1"));
        assertEquals("v1.0", IndCaliberVersion.nextVersion("v1.x"));
        assertEquals("v1.0", IndCaliberVersion.nextVersion("v1.0.1"));
        assertEquals("v1.0", IndCaliberVersion.nextVersion("V1.0"));
        assertEquals("v1.0", IndCaliberVersion.nextVersion("v-1.0"));
    }

    @Test
    void 次版本加一且进位到十() {
        assertEquals("v1.1", IndCaliberVersion.nextVersion("v1.0"));
        assertEquals("v1.10", IndCaliberVersion.nextVersion("v1.9"));
        assertEquals("v1.100", IndCaliberVersion.nextVersion("v1.99"));
    }

    @Test
    void 主版本保留只递增次版本() {
        assertEquals("v2.4", IndCaliberVersion.nextVersion("v2.3"));
        assertEquals("v10.1", IndCaliberVersion.nextVersion("v10.0"));
    }

    @Test
    void 首尾空白容忍后再匹配() {
        assertEquals("v1.3", IndCaliberVersion.nextVersion(" v1.2 "));
    }
}