package org.flowengine.configuration.domain.model.configuration.value;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 配置类型枚举值对象单元测试。
 * 锁定 fromCode 的 null/未知码回落 STRING 容错口径与各类型谓词。
 */
@Tag("dev")
@Tag("local")
class ConfigTypeTest {

    @Test
    void fromCode_null与未知码回落STRING() {
        assertEquals(ConfigType.STRING, ConfigType.fromCode(null));
        assertEquals(ConfigType.STRING, ConfigType.fromCode("bogus"));
        assertEquals(ConfigType.STRING, ConfigType.fromCode(""));
        assertEquals(ConfigType.STRING, ConfigType.fromCode("STRING"));
    }

    @Test
    void fromCode_已知码逐一命中() {
        for (ConfigType type : ConfigType.values()) {
            assertEquals(type, ConfigType.fromCode(type.code()));
        }
        assertEquals(ConfigType.PASSWORD, ConfigType.fromCode("password"));
        assertEquals(ConfigType.DATETIME, ConfigType.fromCode("datetime"));
    }

    @Test
    void 类型谓词口径() {
        assertTrue(ConfigType.STRING.isStringType());
        assertTrue(ConfigType.TEXT.isStringType());
        assertFalse(ConfigType.NUMBER.isStringType());

        assertTrue(ConfigType.NUMBER.isNumberType());
        assertFalse(ConfigType.STRING.isNumberType());

        assertTrue(ConfigType.BOOLEAN.isBooleanType());
        assertFalse(ConfigType.STRING.isBooleanType());

        assertTrue(ConfigType.JSON.isComplexType());
        assertTrue(ConfigType.ARRAY.isComplexType());
        assertFalse(ConfigType.STRING.isComplexType());

        assertTrue(ConfigType.PASSWORD.isSensitive());
        assertFalse(ConfigType.STRING.isSensitive());
        assertFalse(ConfigType.FILE.isSensitive());
    }
}