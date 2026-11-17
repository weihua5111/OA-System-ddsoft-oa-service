package org.flowengine.hr.application.core.support;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;

/**
 * 人事域入参日期解析工具。
 * 20261117-chenweihua：Cmd 日期字段照 partner 口径用 String 透传（前端一律 yyyy-MM-dd 字符串），
 * 服务层统一经此解析 —— 非法格式翻译成中文业务异常，而不是让 Jackson/SQL 抛裸异常。
 * 空串与 null 都解析为 null（可选日期「长期有效为空」的清空语义）。
 */
public final class HrDates {

    private HrDates() {
    }

    /** 解析 yyyy-MM-dd；空白返回 null，非法格式抛「{label}日期格式非法」 */
    public static LocalDate parse(String raw, String label) {
        if (StringUtils.isBlank(raw)) {
            return null;
        }
        try {
            return LocalDate.parse(raw.trim());
        } catch (DateTimeParseException e) {
            throw new ServiceException(label + "日期格式非法，应为 yyyy-MM-dd：" + raw);
        }
    }
}