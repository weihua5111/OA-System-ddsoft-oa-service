package org.flowengine.dataquery.application.support;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.satoken.utils.LoginHelper;

/**
 * 审计字段取值。
 *
 * <p>20261116-chenweihua：LoginHelper 在无登录态（匿名公开页、异步线程）时**会抛异常**，
 * 所以这里统一 try-catch 兜底返回 null。业务代码里到处写 try-catch 只会淹掉真正的错误。
 */
@Slf4j
public final class DataQueryAudit {

    private DataQueryAudit() {
    }

    public static String currentUsername() {
        try {
            return LoginHelper.getUsername();
        } catch (Exception e) {
            log.debug("当前无登录态，审计字段留空");
            return null;
        }
    }

    public static Long currentUserId() {
        try {
            return LoginHelper.getUserId();
        } catch (Exception e) {
            return null;
        }
    }
}
