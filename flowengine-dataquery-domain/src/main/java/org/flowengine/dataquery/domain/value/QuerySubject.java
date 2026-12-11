package org.flowengine.dataquery.domain.value;

import org.flowengine.dataquery.domain.constant.DataQueryCodes;

import java.io.Serial;
import java.io.Serializable;

/**
 * 次数主体：登录用户优先，否则按 IP。
 *
 * <p>：同一个公开链接被多人访问时互不占用额度 —— 登录用户按 userId 计数，
 * 匿名按 IP 计数；拿不到 IP 时落 {@code 0.0.0.0}，保证计数行始终有确定主体。
 * 纯派生规则，无 IO，从公开查询服务收进领域值对象。
 */
public record QuerySubject(String type, String key) implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    public static QuerySubject of(Long userId, String ip) {
        if (userId != null) {
            return new QuerySubject(DataQueryCodes.SUBJECT_USER, String.valueOf(userId));
        }
        return new QuerySubject(DataQueryCodes.SUBJECT_IP, ip == null || ip.isBlank() ? "0.0.0.0" : ip);
    }
}