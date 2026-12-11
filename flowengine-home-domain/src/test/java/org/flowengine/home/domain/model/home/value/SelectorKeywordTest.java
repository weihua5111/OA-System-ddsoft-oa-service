package org.flowengine.home.domain.model.home.value;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 选择器关键词匹配值对象单元测试。
 * 锁定三套启用口径（isBlank/isEmpty/区分大小写）与手机号存量不对称。
 */
@Tag("dev")
@Tag("local")
class SelectorKeywordTest {

    @Test
    void 设计端_null与空白关键词不过滤() {
        assertTrue(SelectorKeyword.matchesDesign("a", "甲", null));
        assertTrue(SelectorKeyword.matchesDesign("a", "甲", ""));
        assertTrue(SelectorKeyword.matchesDesign("a", "甲", "   "));
    }

    @Test
    void 设计端_账号昵称大小写不敏感() {
        assertTrue(SelectorKeyword.matchesDesign("ZhangSan", null, "zhang"));
        assertTrue(SelectorKeyword.matchesDesign(null, "LiSi", "lisi"));
        assertFalse(SelectorKeyword.matchesDesign("zhangsan", "张三", "lisi"));
        assertFalse(SelectorKeyword.matchesDesign(null, null, "x"));
    }

    @Test
    void 运行时_空串不过滤但空白串仍参与过滤() {
        assertTrue(SelectorKeyword.matchesSelector("a", "甲", null));
        assertTrue(SelectorKeyword.matchesSelector("a", "甲", ""));
        assertTrue(SelectorKeyword.matchesSelector("zhang san", "张三", " "));
        assertFalse(SelectorKeyword.matchesSelector("lisi", "李四", " "));
    }

    @Test
    void 运行时_账号昵称大小写不敏感() {
        assertTrue(SelectorKeyword.matchesSelector("ZhangSan", null, "ZHANG"));
        assertTrue(SelectorKeyword.matchesSelector(null, "LiSi", "lisi"));
        assertFalse(SelectorKeyword.matchesSelector("zhangsan", "张三", "wang"));
    }

    @Test
    void 搜索_手机号用小写关键词匹配原始值() {
        assertTrue(SelectorKeyword.matchesSelectorSearch(null, null, "138abc", "ABC"));
        assertFalse(SelectorKeyword.matchesSelectorSearch(null, null, "138ABC", "ABC"));
        // 关键词恒被 lowercase，大写手机号对含字母关键词永远不命中（存量不对称，锁住不修）
        assertFalse(SelectorKeyword.matchesSelectorSearch(null, null, "138ABC", "abc"));
        assertFalse(SelectorKeyword.matchesSelectorSearch(null, null, null, "138"));
    }

    @Test
    void 搜索_账号昵称命中优先于手机号口径() {
        assertTrue(SelectorKeyword.matchesSelectorSearch("ZhangSan", null, null, "zhang"));
        assertTrue(SelectorKeyword.matchesSelectorSearch(null, "LiSi", null, "lisi"));
        assertTrue(SelectorKeyword.matchesSelectorSearch("a", "甲", null, null));
        assertTrue(SelectorKeyword.matchesSelectorSearch("a", "甲", null, ""));
    }

    @Test
    void simplePage_空白过滤词不过滤() {
        assertTrue(SelectorKeyword.matchesSimpleField("zhangsan", null));
        assertTrue(SelectorKeyword.matchesSimpleField("zhangsan", ""));
        assertTrue(SelectorKeyword.matchesSimpleField("zhangsan", "  "));
        assertTrue(SelectorKeyword.matchesSimpleField(null, " "));
    }

    @Test
    void simplePage_区分大小写且null值不命中() {
        assertTrue(SelectorKeyword.matchesSimpleField("zhangsan", "zhang"));
        assertFalse(SelectorKeyword.matchesSimpleField("zhangsan", "Zhang"));
        assertFalse(SelectorKeyword.matchesSimpleField(null, "zhang"));
    }
}