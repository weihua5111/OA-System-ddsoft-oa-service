package org.flowengine.okr.domain.enums;

import org.flowengine.common.core.exception.ServiceException;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * 可见性档位写入侧校验测试。
 * 写入侧必须严：拼错的码落库后会变成「未声明」，悄悄按既有口径放行，
 * 作者以为设成了「仅自己」。读取侧的宽口径（ofCode 返回 null）另有测试覆盖。
 */
@Tag("dev")
class ObjectiveVisibilityEnumTest {

    @Test
    void 六个合法档位全部放行() {
        for (ObjectiveVisibilityEnum v : ObjectiveVisibilityEnum.values()) {
            assertEquals(v, ObjectiveVisibilityEnum.requireValid(v.getCode()));
        }
    }

    @Test
    void 未知码与null拒绝且文案一致() {
        assertEquals("可见性档位不合法：public",
                assertThrows(ServiceException.class,
                        () -> ObjectiveVisibilityEnum.requireValid("public")).getMessage());
        assertEquals("可见性档位不合法：null",
                assertThrows(ServiceException.class,
                        () -> ObjectiveVisibilityEnum.requireValid(null)).getMessage());
        assertEquals("可见性档位不合法：PRIVATE",
                assertThrows(ServiceException.class,
                        () -> ObjectiveVisibilityEnum.requireValid("PRIVATE")).getMessage(),
                "码表是小写，大写脏值不得静默放行");
    }
}