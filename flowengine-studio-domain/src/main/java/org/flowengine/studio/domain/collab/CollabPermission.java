package org.flowengine.studio.domain.collab;

/**
 * 协作权限值对象：角色 → 可分配性 / 可执行操作的纯判定。
 *
 * <p>这两条规则原先散在 StudioCollabApplicationService 的私有方法里
 * （isAssignable / allowed），入参只有角色与操作类别，不涉及房间、会话或仓储状态，
 * 属于领域规则，收进本值对象统一口径。应用层只保留需要仓储与登录态的编排。
 *
 * <p>本类只做判定，不抛异常、不碰消息与数据库：拒绝帧的组装、成员落库
 * 仍由应用层完成。
 */
public final class CollabPermission {

    private CollabPermission() {
    }

    /**
     * 角色是否允许被分配给成员（分享链接加入 / 所有者改角色）。
     * owner 不在白名单：所有权不经分享链接或改角色接口转移。
     */
    public static boolean isAssignable(String role) {
        return "editor".equals(role) || "commenter".equals(role) || "viewer".equals(role);
    }

    /**
     * 角色是否允许提交某类操作。
     * owner / editor 全放行；commenter 只放行 comment. 前缀；其余（含 viewer、未知角色）一律拒绝。
     */
    public static boolean allowed(String role, String kind) {
        if ("owner".equals(role) || "editor".equals(role)) {
            return true;
        }
        if ("commenter".equals(role)) {
            return kind.startsWith("comment.");
        }
        return false;
    }
}