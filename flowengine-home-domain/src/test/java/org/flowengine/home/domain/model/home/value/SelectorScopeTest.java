package org.flowengine.home.domain.model.home.value;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 选择器范围值对象单元测试。
 * 锁定前缀路由顺序、精确匹配口径、null/非法 ID 的异常类型与文案。
 */
@Tag("dev")
@Tag("local")
class SelectorScopeTest {

    @Test
    void 路由_often与fav按前缀命中() {
        assertEquals(SelectorScope.Kind.OFTEN, SelectorScope.resolve("$often").kind());
        assertEquals(SelectorScope.Kind.OFTEN, SelectorScope.resolve("$often:extra").kind());
        assertEquals(SelectorScope.Kind.FAVORITE, SelectorScope.resolve("$fav").kind());
        assertEquals(SelectorScope.Kind.FAVORITE, SelectorScope.resolve("$favorite").kind());
        assertNull(SelectorScope.resolve("$often").targetId());
    }

    @Test
    void 路由_grp与dept解析目标ID() {
        SelectorScope grp = SelectorScope.resolve("$grp:12");
        assertEquals(SelectorScope.Kind.GROUP, grp.kind());
        assertEquals(12L, grp.targetId());
        SelectorScope dept = SelectorScope.resolve("$dept:10");
        assertEquals(SelectorScope.Kind.DEPT, dept.kind());
        assertEquals(10L, dept.targetId());
        assertEquals(-5L, SelectorScope.resolve("$grp:-5").targetId());
    }

    @Test
    void 路由_无冒号前缀与未知类型落搜索() {
        assertEquals(SelectorScope.Kind.SEARCH, SelectorScope.resolve("$grp").kind());
        assertEquals(SelectorScope.Kind.SEARCH, SelectorScope.resolve("$deptX").kind());
        assertEquals(SelectorScope.Kind.SEARCH, SelectorScope.resolve("").kind());
        assertEquals(SelectorScope.Kind.SEARCH, SelectorScope.resolve("abc").kind());
    }

    @Test
    void 路由_判定顺序often先于fav() {
        assertEquals(SelectorScope.Kind.OFTEN, SelectorScope.resolve("$often$fav").kind());
    }

    @Test
    void 路由_null类型抛NullPointerException() {
        assertThrows(NullPointerException.class, () -> SelectorScope.resolve(null));
    }

    @Test
    void 路由_非法ID抛NumberFormatException文案逐字() {
        NumberFormatException grp = assertThrows(NumberFormatException.class,
                () -> SelectorScope.resolve("$grp:abc"));
        assertEquals("For input string: \"abc\"", grp.getMessage());
        NumberFormatException dept = assertThrows(NumberFormatException.class,
                () -> SelectorScope.resolve("$dept:"));
        assertEquals("For input string: \"\"", dept.getMessage());
    }

    @Test
    void 设计端名单_精确匹配区别于前缀口径() {
        assertTrue(SelectorScope.isOftenListId("$often"));
        assertFalse(SelectorScope.isOftenListId("$oftenX"));
        assertFalse(SelectorScope.isOftenListId(null));
        assertTrue(SelectorScope.isFavoriteListId("$favorite"));
        assertFalse(SelectorScope.isFavoriteListId("$favoriteX"));
        assertFalse(SelectorScope.isFavoriteListId("$fav"));
        assertFalse(SelectorScope.isFavoriteListId(null));
    }
}