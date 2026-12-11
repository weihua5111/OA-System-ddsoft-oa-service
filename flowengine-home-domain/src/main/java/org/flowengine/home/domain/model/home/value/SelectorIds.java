package org.flowengine.home.domain.model.home.value;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 选择器名单 ID 解析（值对象）。
 *
 * <p>依赖：无（纯 JDK）。被依赖：UserSelectorDesignService。
 * 约束：两套解析口径刻意分立——名单路径 trim 后按首次出现去重并保留非法原串，
 * csv 路径跳过空段且静默忽略非法段；合并会改变任一链路的容错表现。
 */
public final class SelectorIds {

    /** 解析结果：values 按首次出现顺序去重；invalid 保留原始串供调用方记日志（日志属编排副作用不进领域） */
    public record Parsed(Set<Long> values, List<String> invalid) {
    }

    private SelectorIds() {
    }

    // 20261212-chenweihua 名单 ID 解析收进值对象：trim、非法/null 忽略、LinkedHashSet 顺序逐字保持
    public static Parsed parseLenient(List<String> ids) {
        Set<Long> values = new LinkedHashSet<>();
        List<String> invalid = new ArrayList<>();
        for (String id : ids == null ? List.<String>of() : ids) {
            try {
                values.add(Long.valueOf(id.trim()));
            } catch (NumberFormatException | NullPointerException e) {
                invalid.add(id);
            }
        }
        return new Parsed(values, invalid);
    }

    /** 逗号分隔解析（simple-list 兼容路径）：空白入参落空集，trim、空段与非法段跳过、去重 */
    public static Set<Long> parseCsv(String ids) {
        if (ids == null || ids.isBlank()) {
            return Set.of();
        }
        return Arrays.stream(ids.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .map(s -> {
                    try {
                        return Long.valueOf(s);
                    } catch (NumberFormatException e) {
                        return null;
                    }
                })
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
    }
}