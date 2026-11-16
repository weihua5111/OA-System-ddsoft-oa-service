package org.flowengine.dataquery.domain.common;

import org.flowengine.common.core.exception.ServiceException;

/**
 * 前端传来的雪花 id 一律按字符串接收（JS Number 只有 53 位精度），这里统一转 Long。
 * 20261116-chenweihua：与伙伴模块 PartnerIds 同口径，避免各控制器各写一份 parse。
 */
public final class Ids {

    private Ids() {
    }

    public static Long parse(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new ServiceException("缺少 id 参数");
        }
        try {
            return Long.valueOf(raw.trim());
        } catch (NumberFormatException e) {
            throw new ServiceException("id 参数不合法：" + raw);
        }
    }
}
