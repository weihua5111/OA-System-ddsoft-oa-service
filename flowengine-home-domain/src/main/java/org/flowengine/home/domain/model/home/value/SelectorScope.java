package org.flowengine.home.domain.model.home.value;

/**
 * 选择器名单范围（值对象）。
 *
 * <p>依赖：无（纯 JDK）。被依赖：UserSelectorService / UserSelectorDesignService。
 * 约束：运行时路由按前缀 startsWith、设计端名单按精确 equals，两套口径刻意并存，
 * 看似不一致也不合并（前端两条链路各自依赖其一）。
 */
public record SelectorScope(Kind kind, Long targetId) {

    public enum Kind { OFTEN, FAVORITE, GROUP, DEPT, SEARCH }

    // 20261212-chenweihua 前缀路由收进值对象：判定顺序与解析口径逐字保持，
    // null type 沿用 startsWith 的 NullPointerException，非法 ID 沿用 parseLong 的 NumberFormatException
    public static SelectorScope resolve(String type) {
        if (type.startsWith("$often")) {
            return new SelectorScope(Kind.OFTEN, null);
        }
        if (type.startsWith("$fav")) {
            return new SelectorScope(Kind.FAVORITE, null);
        }
        if (type.startsWith("$grp:")) {
            return new SelectorScope(Kind.GROUP, Long.parseLong(type.substring(5)));
        }
        if (type.startsWith("$dept:")) {
            return new SelectorScope(Kind.DEPT, Long.parseLong(type.substring(6)));
        }
        return new SelectorScope(Kind.SEARCH, null);
    }

    /** 设计端常用名单：精确匹配，区别于运行时 $often 前缀口径 */
    public static boolean isOftenListId(String id) {
        return "$often".equals(id);
    }

    /** 设计端收藏名单：精确匹配，$favoriteX 之类不算收藏 */
    public static boolean isFavoriteListId(String id) {
        return "$favorite".equals(id);
    }
}