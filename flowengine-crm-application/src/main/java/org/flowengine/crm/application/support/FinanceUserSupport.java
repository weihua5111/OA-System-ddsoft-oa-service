package org.flowengine.crm.application.support;

import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.satoken.utils.LoginHelper;

/**
 * 财务域当前登录人读取。
 * 20261026-chenweihua：复用项目既有的 LoginHelper，不自造 ThreadLocal ——
 * 每个域各造一套登录上下文必然出现「有的域拿得到、有的域拿不到」的诡异不一致。
 *
 * <p>取不到登录人时一律返回 null 而不是抛异常：定时任务、种子脚本、单元测试都会在无登录态下调用服务，
 * 让它们崩掉没有意义。是否因此收紧数据权限，由调用方按业务口径决定。
 */
public final class FinanceUserSupport {

    private FinanceUserSupport() {
    }

    /** 当前登录人 id；未登录返回 null */
    public static Long currentUserId() {
        try {
            return LoginHelper.getUserId();
        } catch (Exception e) {
            return null;
        }
    }

    /** 当前登录人展示名（昵称优先，取不到昵称退回账号名）；未登录返回 null */
    public static String currentUserName() {
        try {
            String nickName = LoginHelper.getNickName();
            if (StringUtils.isNotBlank(nickName)) {
                return nickName;
            }
            return LoginHelper.getUsername();
        } catch (Exception e) {
            return null;
        }
    }

    /** 当前登录人部门 id；未登录返回 null */
    public static Long currentDeptId() {
        try {
            return LoginHelper.getDeptId();
        } catch (Exception e) {
            return null;
        }
    }

    /** 是否超级管理员（超管不受「只看自己的数据」收敛） */
    public static boolean isSuperAdmin() {
        try {
            return LoginHelper.isSuperAdmin();
        } catch (Exception e) {
            return false;
        }
    }
}
