package org.flowengine.answer.api.web;

import org.flowengine.common.core.exception.ServiceException;

import java.util.ArrayList;
import java.util.List;

/**
 * 问答接口层雪花 ID 解析工具（Task 10，照脚手架 §6.3 StudioIds 先例）。
 * 20261126-chenweihua：雪花 ID 是 19 位，超 JS 最大安全整数（2^53-1），前端只能按字符串传输，
 * 路径参数一律 String 接收再经本类还原 Long。
 *
 * <p><b>为什么放 web 包而非 brief 写的 api/support</b>：本类按 brief 钉死 package-private，
 * 而 7 个 Controller 都在 org.flowengine.answer.api.web——support 包对 web 包不可见，
 * 照 StudioIds「与消费方同包」先例落在 web 包，包私有才能成立。
 *
 * <p>语义与 StudioIds 的差异（本域裁决）：空白返回 null（供可选查询参数透传，
 * 必填场景由应用服务的「XXID不能为空」守卫兜底）；格式非法/非正数抛 ServiceException
 * 而非静默跳过——与 answer 应用层 parseId 的「格式不正确」口径一致，错误可读可定位。
 */
final class AnswerIds {

    private AnswerIds() {
    }

    /**
     * 解析单个 ID。
     *
     * @param raw 字符串形式的雪花 ID
     * @return 正数 Long；null/空白返回 null（调用方/应用层判空）
     * @throws ServiceException 格式非法或非正数（雪花 ID 恒为正）
     */
    static Long parse(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            long value = Long.parseLong(raw.trim());
            if (value <= 0) {
                throw new ServiceException("ID格式不正确");
            }
            return value;
        } catch (NumberFormatException e) {
            throw new ServiceException("ID格式不正确");
        }
    }

    /**
     * 解析 ID 列表（邀请 userIds 等 body 场景）。
     * null/空项跳过；非法项抛 ServiceException（与 {@link #parse} 语义一致）。
     *
     * @return 有效 ID 列表（可能为空，但不会是 null）
     */
    static List<Long> parseList(List<String> raws) {
        if (raws == null || raws.isEmpty()) {
            return List.of();
        }
        List<Long> ids = new ArrayList<>(raws.size());
        for (String raw : raws) {
            Long id = parse(raw);
            if (id != null) {
                ids.add(id);
            }
        }
        return ids;
    }
}
