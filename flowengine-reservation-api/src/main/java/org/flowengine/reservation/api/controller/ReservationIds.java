package org.flowengine.reservation.api.controller;

import org.flowengine.common.core.exception.ServiceException;

/**
 * 路径/查询参数里的雪花 ID 解析。
 * 20261007-chenweihua：出参里的 ID 一律是 String（防 JS 精度丢失），入参自然也是 String，
 * 因此每个 Controller 都要做一次「String → Long」。集中一处而不是各控制器各写一遍，
 * 是为了让报错文案统一——「ID 格式错误：abc」比 Spring 默认的
 * 「Failed to convert value of type 'java.lang.String' to required type 'java.lang.Long'」
 * 对前端联调友好得多，后者会被前端当成 500 而不是参数问题。
 *
 * <p>非法格式直接抛 ServiceException（规范 §5.5：统一业务异常类型）而不是返回 null：
 * 返回 null 会让上层报「订单ID不能为空」，把「ID 写错了」误导成「没传 ID」。
 */
final class ReservationIds {

    private ReservationIds() {
    }

    /**
     * 解析必填 ID。
     *
     * @param raw   原始字符串
     * @param label 字段中文名，用于报错
     * @return 主键
     */
    static Long required(String raw, String label) {
        if (raw == null || raw.isBlank()) {
            throw new ServiceException(label + "不能为空");
        }
        try {
            return Long.valueOf(raw.trim());
        } catch (NumberFormatException e) {
            throw new ServiceException(label + "格式错误：" + raw);
        }
    }

    /**
     * 解析可空 ID。
     *
     * @param raw   原始字符串
     * @param label 字段中文名，用于报错
     * @return 主键，未传返回 null
     */
    static Long optional(String raw, String label) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        return required(raw, label);
    }
}
