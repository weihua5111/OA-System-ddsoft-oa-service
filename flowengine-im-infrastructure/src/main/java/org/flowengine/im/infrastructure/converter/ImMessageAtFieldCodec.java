package org.flowengine.im.infrastructure.converter;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * im_message.at_user_ids / at_all 两列在「领域层列表/布尔」与「库中逗号串/0-1」之间的统一编解码。
 * <p>
 * 仓储与 MapStruct 转换器共用同一份口径，避免两处序列化规则漂移。
 */
public final class ImMessageAtFieldCodec {

    private ImMessageAtFieldCodec() {
    }

    /** 提及 ID 列表 → 逗号串；空列表写 null，避免历史数据里出现无意义的空串。 */
    public static String joinAtUserIds(List<String> atUserIds) {
        if (atUserIds == null || atUserIds.isEmpty()) {
            return null;
        }
        return atUserIds.stream()
                .filter(id -> id != null && !id.isBlank())
                .map(String::trim)
                .distinct()
                .collect(Collectors.joining(","));
    }

    /** 逗号串 → 提及 ID 列表；无提及返回空列表，上层不必判 null。 */
    public static List<String> splitAtUserIds(String raw) {
        if (raw == null || raw.isBlank()) {
            return List.of();
        }
        return Arrays.stream(raw.split(","))
                .map(String::trim)
                .filter(id -> !id.isEmpty())
                .distinct()
                .toList();
    }

    /** at_all 列（0/1）→ 领域层布尔。 */
    public static boolean toAtAllFlag(Integer atAll) {
        return atAll != null && atAll != 0;
    }

    /** 领域层布尔 → at_all 列（0/1）。 */
    public static Integer toAtAllColumn(boolean atAll) {
        return atAll ? 1 : 0;
    }
}
