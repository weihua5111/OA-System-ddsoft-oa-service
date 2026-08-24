package org.flowengine.cms.domain.model.cms.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 文章推荐位枚举
 */
@Getter
@AllArgsConstructor
public enum ArticlePosidEnum {

    HOMEPAGE_HIGHLIGHT("1", "首页焦点图"),
    CATEGORY_RECOMMEND("2", "栏目页文章推荐");

    public static final String CODE_HOMEPAGE = "1";
    public static final String CODE_CATEGORY = "2";

    private final String code;
    private final String desc;

    public static boolean hasHomepageHighlight(String posid) {
        return posid != null && posid.contains(CODE_HOMEPAGE);
    }

    public static boolean hasCategoryRecommend(String posid) {
        return posid != null && posid.contains(CODE_CATEGORY);
    }
}