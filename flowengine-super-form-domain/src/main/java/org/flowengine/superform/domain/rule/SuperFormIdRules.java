package org.flowengine.superform.domain.rule;

import org.flowengine.common.core.utils.StringUtils;

import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 超级表单逗号分隔 ID 名单的纯规则（无状态、无 IO、可单测）。
 * <p>
 * 依赖 / 被依赖 / 约束：只依赖 JDK 与 common.core；被实例/评论实体与协作应用服务委托；
 * 不碰仓储与登录上下文。20261212 自两个应用服务的同构 join/split 收进单一真源。
 * <p>
 * 去重与不去重是两套刻意并存的口径：协作人集合/评论标签/实例协作人展示去重，
 * 评论 @人员列表与绑定业务类型不去重（前端按原样消费），不得互相合并。
 */
public final class SuperFormIdRules {

    private SuperFormIdRules() {
    }

    /** ID 列表拼成逗号分隔字符串（去空白、去空项、去重保序）；null/空列表落空串 */
    public static String join(List<String> ids) {
        if (ids == null || ids.isEmpty()) {
            return "";
        }
        return ids.stream()
                .filter(Objects::nonNull)
                .map(String::trim)
                .filter(StringUtils::isNotBlank)
                .distinct()
                .collect(Collectors.joining(","));
    }

    /** 逗号分隔字符串拆成列表（去空白、去空项，不去重） */
    public static List<String> split(String text) {
        if (StringUtils.isBlank(text)) {
            return List.of();
        }
        return Arrays.stream(text.split(","))
                .map(String::trim)
                .filter(StringUtils::isNotBlank)
                .toList();
    }

    /** 逗号分隔字符串拆成列表（去空白、去空项、去重保序） */
    public static List<String> splitDistinct(String text) {
        if (StringUtils.isBlank(text)) {
            return List.of();
        }
        return Arrays.stream(text.split(","))
                .map(String::trim)
                .filter(StringUtils::isNotBlank)
                .distinct()
                .toList();
    }

    /**
     * 逗号分隔字符串拆成集合（去空白、去空项、去重保序）。
     * <p>
     * 空白输入返回不可变空集：未登录（userId=null）时 contains(null) 抛 NPE
     * 是存量语义，刻意保持，不得换成允许 null 的集合。
     */
    public static Set<String> splitDistinctSet(String text) {
        if (StringUtils.isBlank(text)) {
            return Set.of();
        }
        return Arrays.stream(text.split(","))
                .map(String::trim)
                .filter(StringUtils::isNotBlank)
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }
}