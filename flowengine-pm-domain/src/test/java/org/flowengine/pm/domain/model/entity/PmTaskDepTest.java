package org.flowengine.pm.domain.model.entity;

import org.flowengine.common.core.exception.ServiceException;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * 依赖类型白名单测试：缺省 FS、四类合法、大小写敏感（与 MS Project 记法一致）。
 */
@Tag("dev")
class PmTaskDepTest {

    @Test
    void 类型_缺省FS() {
        assertEquals("FS", PmTaskDep.normalizeType(null));
    }

    @Test
    void 类型_四类合法原样保留() {
        assertEquals("FS", PmTaskDep.normalizeType("FS"));
        assertEquals("SS", PmTaskDep.normalizeType("SS"));
        assertEquals("FF", PmTaskDep.normalizeType("FF"));
        assertEquals("SF", PmTaskDep.normalizeType("SF"));
    }

    @Test
    void 类型_非法与小写拒绝() {
        assertEquals("依赖类型只能是 FS/SS/FF/SF",
                assertThrows(ServiceException.class, () -> PmTaskDep.normalizeType("XX")).getMessage());
        assertEquals("依赖类型只能是 FS/SS/FF/SF",
                assertThrows(ServiceException.class, () -> PmTaskDep.normalizeType("fs")).getMessage());
        assertEquals("依赖类型只能是 FS/SS/FF/SF",
                assertThrows(ServiceException.class, () -> PmTaskDep.normalizeType("")).getMessage());
    }
}