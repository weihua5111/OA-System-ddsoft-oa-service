package org.flowengine.hr.domain.common;

import org.flowengine.common.core.exception.ServiceException;

import java.util.ArrayList;
import java.util.List;

/**
 * 路径 id 解析工具（照 partner PartnerIds 同构）。
 * 20261117-chenweihua：契约规定 id 是字符串雪花（前端一律按字符串处理），
 * Controller 路径参数按 String 接收后在这里转 Long ——
 * 不让 Spring 直接绑 Long，非法 id 会变成 400 类型转换错误而不是统一业务异常外壳。
 */
public final class HrIds {

    private HrIds() {
    }

    /** 单个 id：空或非法一律抛业务异常（HTTP 200 + code=500 + 中文 msg） */
    public static Long parse(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new ServiceException("id 不能为空");
        }
        try {
            return Long.valueOf(raw.trim());
        } catch (NumberFormatException e) {
            throw new ServiceException("id 格式非法：" + raw);
        }
    }

    /** 逗号分隔的 id 列表（DELETE /hr/{resource}/{id1,id2}），空段跳过 */
    public static List<Long> parseList(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new ServiceException("id 不能为空");
        }
        List<Long> ids = new ArrayList<>();
        for (String part : raw.split(",")) {
            if (part.isBlank()) {
                continue;
            }
            ids.add(parse(part));
        }
        if (ids.isEmpty()) {
            throw new ServiceException("id 不能为空");
        }
        return ids;
    }
}
