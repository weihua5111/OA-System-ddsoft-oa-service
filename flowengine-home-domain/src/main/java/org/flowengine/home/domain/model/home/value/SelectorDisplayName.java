package org.flowengine.home.domain.model.home.value;

/**
 * 选择器展示名（值对象）。
 *
 * <p>依赖：无（纯 JDK）。被依赖：UserSelectorDesignService。
 * 约束：昵称优先、空白回落账号的单一真源——展示行组装与名单回填共用，
 * 原先两处各写一遍，收拢后口径不会再分叉。
 */
public final class SelectorDisplayName {

    private SelectorDisplayName() {
    }

    // 20261212-chenweihua 展示名缺省规则收进值对象：昵称非空白优先，否则回落账号
    public static String resolve(String nickName, String userName) {
        return nickName != null && !nickName.isBlank() ? nickName : userName;
    }
}