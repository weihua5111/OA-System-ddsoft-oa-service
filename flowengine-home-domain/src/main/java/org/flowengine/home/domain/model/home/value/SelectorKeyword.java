package org.flowengine.home.domain.model.home.value;

/**
 * 选择器关键词匹配（值对象）。
 *
 * <p>依赖：无（纯 JDK）。被依赖：UserSelectorService / UserSelectorDesignService。
 * 约束：三套启用口径刻意并存——设计端 isBlank（空白不过滤）、运行时 isEmpty
 * （空白串仍参与过滤）、simple-page 区分大小写；手机号用小写关键词匹配原始值的
 * 存量不对称也逐字保持，哪怕看起来是 bug 也不修。
 */
public final class SelectorKeyword {

    private SelectorKeyword() {
    }

    /** 设计端口径：空白关键词不过滤；账号/昵称大小写不敏感 */
    public static boolean matchesDesign(String userName, String nickName, String keyword) {
        if (keyword == null || keyword.isBlank()) {
            return true;
        }
        String kw = keyword.toLowerCase();
        return containsLowerCase(userName, kw) || containsLowerCase(nickName, kw);
    }

    /** 运行时部门口径：空串不过滤，空白串仍按字面过滤（isEmpty 而非 isBlank，存量口径） */
    public static boolean matchesSelector(String userName, String nickName, String keyword) {
        if (keyword == null || keyword.isEmpty()) {
            return true;
        }
        String kw = keyword.toLowerCase();
        return containsLowerCase(userName, kw) || containsLowerCase(nickName, kw);
    }

    /** 运行时全员搜索口径：额外匹配手机号；手机号原样 contains 小写关键词（存量不对称，不修） */
    public static boolean matchesSelectorSearch(String userName, String nickName, String phonenumber, String keyword) {
        if (keyword == null || keyword.isEmpty()) {
            return true;
        }
        String kw = keyword.toLowerCase();
        return containsLowerCase(userName, kw) || containsLowerCase(nickName, kw)
                || (phonenumber != null && phonenumber.contains(kw));
    }

    /** simple-page 口径：空白过滤词不过滤；区分大小写 contains */
    public static boolean matchesSimpleField(String value, String filter) {
        return filter == null || filter.isBlank() || (value != null && value.contains(filter));
    }

    private static boolean containsLowerCase(String value, String lowerCaseKeyword) {
        return value != null && value.toLowerCase().contains(lowerCaseKeyword);
    }
}