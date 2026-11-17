package org.flowengine.hr.domain.common;

import org.flowengine.common.core.exception.ServiceException;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * 20261117-chenweihua：B0-T7 路径 id 解析纯规则测试（String 雪花 id 口径）。
 * 钉住：非法 id 必须翻译成中文业务异常（统一异常外壳），而不是 NumberFormatException 裸抛；
 * 逗号列表空段跳过、全空拒绝。
 */
@Tag("dev")
class HrIdsTest {

    @Test
    void 单个id_合法字符串雪花_解析为Long() {
        assertEquals(1987654321012345678L, HrIds.parse("1987654321012345678"));
        assertEquals(42L, HrIds.parse(" 42 "), "前后空白应容忍");
    }

    @Test
    void 单个id_空与非数字_中文业务异常() {
        assertEquals("id 不能为空", assertThrows(ServiceException.class, () -> HrIds.parse(null)).getMessage());
        assertEquals("id 不能为空", assertThrows(ServiceException.class, () -> HrIds.parse("  ")).getMessage());
        assertEquals("id 格式非法：abc",
                assertThrows(ServiceException.class, () -> HrIds.parse("abc")).getMessage());
    }

    @Test
    void 列表id_逗号分隔_空段跳过() {
        assertEquals(List.of(11L, 22L, 33L), HrIds.parseList("11,,22, ,33"));
    }

    @Test
    void 列表id_全空段或含非法段_拒绝() {
        assertEquals("id 不能为空",
                assertThrows(ServiceException.class, () -> HrIds.parseList(" , , ")).getMessage());
        assertEquals("id 格式非法：x",
                assertThrows(ServiceException.class, () -> HrIds.parseList("11,x")).getMessage());
    }
}