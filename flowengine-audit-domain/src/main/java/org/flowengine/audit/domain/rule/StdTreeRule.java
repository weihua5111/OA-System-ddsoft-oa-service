package org.flowengine.audit.domain.rule;

import org.flowengine.common.core.exception.ServiceException;

/**
 * R-HB-002：业务领域树 / 风险地图树层级与环路守卫。
 * 规则：层级只允许 1–4 级；禁止把节点移动到自身或子孙节点之下（成环）；移动后子树高度不得超过 4 级。
 */
public final class StdTreeRule {

    public static final int MAX_LEVEL = 4;

    private StdTreeRule() {
    }

    public static void assertLevel(int level) {
        if (level < 1 || level > MAX_LEVEL) {
            throw new ServiceException("AUD-STD-422 树节点层级只允许 1–" + MAX_LEVEL + " 级，当前：" + level, 422);
        }
    }

    /** ancestorPath 是否为 descendantPath 的祖先（含自身），path 为 /id/id 形式。 */
    public static boolean isAncestorOrSelf(String ancestorPath, String descendantPath) {
        if (ancestorPath == null || descendantPath == null) {
            return false;
        }
        return descendantPath.equals(ancestorPath) || descendantPath.startsWith(ancestorPath + "/");
    }

    public static void assertNoCycle(String nodePath, String newParentPath) {
        if (nodePath != null && isAncestorOrSelf(nodePath, newParentPath)) {
            throw new ServiceException("AUD-STD-409 不能移动到自身或子孙节点之下，存在环路", 409);
        }
    }

    public static int newLevel(int parentLevel) {
        int level = parentLevel + 1;
        assertLevel(level);
        return level;
    }

    /**
     * 移动可行性：子树在新父级下的最高层级不得超过 MAX_LEVEL。
     *
     * @param subtreeHeight 子树相对当前节点的最大深度（叶子节点为 0）
     * @param newParentLevel 新父级层级（根节点视为 0）
     */
    public static void assertMoveFeasible(int subtreeHeight, int newParentLevel) {
        int newTop = newParentLevel + 1;
        if (newTop + subtreeHeight > MAX_LEVEL) {
            throw new ServiceException("AUD-STD-422 移动后树层级将超过 " + MAX_LEVEL + " 级", 422);
        }
    }
}
