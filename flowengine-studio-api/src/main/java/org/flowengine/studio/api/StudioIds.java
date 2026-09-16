package org.flowengine.studio.api;

import lombok.extern.slf4j.Slf4j;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;

/**
 * Studio 接口层 ID 解析工具
 * <p>
 * 20260916-chenweihua: 雪花 ID 是 19 位，而 JavaScript 的最大安全整数只有 2^53-1（16 位），
 * 前端只能把它当字符串传输，因此每个 Controller 都要把 String 还原成 Long。
 * 解析失败时返回 null 或跳过该元素，让调用方能给出「ID 格式错误」这类可读提示；
 * 若直接用 Long 接参，格式异常会被 Spring 拦成 400，日志里看不出是哪条数据出的问题。
 * <p>
 * 与既有 Project / Page 两个 Controller 里的同名私有方法逻辑一致，
 * 新接口统一走这里，避免每加一个实体就复制一份解析代码。
 *
 * @author chenweihua
 */
@Slf4j
final class StudioIds {

    private StudioIds() {
    }

    /**
     * 解析单个 ID
     *
     * @param id 字符串形式的雪花 ID
     * @return 解析成功返回 Long；为空或格式非法返回 null（调用方必须判空）
     */
    static Long parse(String id) {
        if (id == null || id.isBlank()) {
            return null;
        }
        try {
            return Long.valueOf(id.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /**
     * 解析逗号分隔的 ID 列表
     * <p>
     * 空项与格式非法项直接跳过，保证返回的列表中每个元素都是有效 Long。
     *
     * @param ids 逗号分隔的 ID 字符串，如 "123,456"
     * @return 有效 ID 列表（可能为空，但不会是 null）
     */
    static List<Long> parseList(String ids) {
        if (ids == null || ids.isBlank()) {
            return List.of();
        }
        return Arrays.stream(ids.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .map(s -> {
                    try {
                        return Long.valueOf(s);
                    } catch (NumberFormatException e) {
                        log.warn("[Studio] 跳过无效ID: {}", s);
                        return null;
                    }
                })
                .filter(Objects::nonNull)
                .toList();
    }
}
