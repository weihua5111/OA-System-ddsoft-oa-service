package org.flowengine.domain.model.role.value;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * 数据范围码值解析测试。
 *
 * <p>核心是一条安全不变量：**无法识别的码值不得被解释成「全部数据权限」**。
 * 原实现对 null 与未知码都返回 ALL，于是一个脏值、或一次码表调整，
 * 就会让该角色静默获得全量可见，而且不打日志、不报错。
 *
 * <p>同时锁住与拦截器侧 {@code DataScopeType.findCode} 的口径一致：
 * 两者都「未知返回 null」。若哪天有人把这里改回 fail-open，
 * 同一个 sys_role.data_scope 就会在两套实现里被解释成相反的宽严。
 */
@Tag("dev")
class DataScopeTest {

    @Test
    void 六个合法码值各自解析正确() {
        assertEquals(DataScope.ALL, DataScope.fromCode("1"));
        assertEquals(DataScope.CUSTOM, DataScope.fromCode("2"));
        assertEquals(DataScope.DEPT, DataScope.fromCode("3"));
        assertEquals(DataScope.DEPT_AND_CHILDREN, DataScope.fromCode("4"));
        assertEquals(DataScope.SELF, DataScope.fromCode("5"));
        assertEquals(DataScope.DEPT_OR_SELF, DataScope.fromCode("6"));
    }

    /** 这是本次修掉的隐患：未知码曾经返回 ALL。 */
    @Test
    void 未知码不得被解释成全部权限() {
        assertNull(DataScope.fromCode("99"), "非法码值必须返回 null，不能当成 ALL");
        assertNull(DataScope.fromCode("0"));
        assertNull(DataScope.fromCode("ALL"), "传枚举名而不是码值也算未知");
        assertNull(DataScope.fromCode(" 1 "), "带空白的值不做隐式 trim，避免两套实现宽严不一");
    }

    @Test
    void 空值与空串返回null而不是ALL() {
        assertNull(DataScope.fromCode(null));
        assertNull(DataScope.fromCode(""));
        assertNull(DataScope.fromCode("   "));
    }

    /** 枚举 == 对 null 安全，所以返回 null 不会让消费点 NPE。 */
    @Test
    void null与枚举比较不抛异常() {
        DataScope scope = DataScope.fromCode("bogus");
        assertEquals(false, scope == DataScope.ALL);
        assertEquals(false, scope == DataScope.SELF);
    }
}
