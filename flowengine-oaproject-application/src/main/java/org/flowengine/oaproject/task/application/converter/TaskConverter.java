package org.flowengine.oaproject.task.application.converter;

import org.flowengine.oaproject.task.application.dto.OaTaskVO;
import org.flowengine.oaproject.task.common.constant.OaTaskStatus;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskPO;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * 协同任务 PO ↔ VO 转换器
 *
 * @author 陈伟华
 * @since JDK 25
 */
public final class TaskConverter {

    private TaskConverter() {
    }

    public static final String SPLITTER = ",";

    /** 逗号分隔字符串 → Long 列表（容忍空/null） */
    public static List<Long> toLongList(String text) {
        if (text == null || text.isBlank()) {
            return List.of();
        }
        return Arrays.stream(text.split(SPLITTER))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .map(TaskConverter::parseLong)
                .filter(Objects::nonNull)
                .collect(Collectors.toList());
    }

    /** 逗号分隔字符串 → String 列表 */
    public static List<String> toStringList(String text) {
        if (text == null || text.isBlank()) {
            return List.of();
        }
        return Arrays.stream(text.split(SPLITTER))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .collect(Collectors.toList());
    }

    /** Long 列表 → 逗号分隔字符串 */
    public static String joinLong(List<Long> list) {
        if (list == null || list.isEmpty()) {
            return null;
        }
        return list.stream().filter(Objects::nonNull)
                .map(String::valueOf)
                .collect(Collectors.joining(SPLITTER));
    }

    /** String 列表 → 逗号分隔字符串 */
    public static String joinString(List<String> list) {
        if (list == null || list.isEmpty()) {
            return null;
        }
        return String.join(SPLITTER, list);
    }

    private static Long parseLong(String s) {
        try {
            return Long.valueOf(s);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /**
     * PO → VO
     */
    public static OaTaskVO toVO(CollabTaskPO po) {
        if (po == null) {
            return null;
        }
        return new OaTaskVO(
                po.getId(),
                po.getTaskNo(),
                po.getTitle(),
                po.getDescription(),
                po.getType(),
                po.getCategory(),
                po.getStatus(),
                OaTaskStatus.nameOf(po.getStatus()),
                po.getPriority(),
                po.getParentId(),
                po.getRootId(),
                po.getLevel(),
                po.getOwnerId(),
                po.getCreatorId(),
                toLongList(po.getParticipantIds()),
                toLongList(po.getCcIds()),
                po.getAssigneeType(),
                po.getDeptId(),
                po.getProjectId(),
                po.getModuleId(),
                po.getPlanStart(),
                po.getPlanEnd(),
                po.getActualStart(),
                po.getActualEnd(),
                po.getDueDate(),
                po.getCompleteTime(),
                po.getEstHours(),
                po.getActualHours(),
                po.getWeight(),
                po.getProgress(),
                po.getRiskLevel(),
                po.getAcceptanceCriteria(),
                toStringList(po.getTags()),
                toLongList(po.getWatchers()),
                // 20261022-chenweihua：相关目标 / 相关项目 / 监控人（CSV 反解为列表）
                toLongList(po.getGoalIds()),
                toLongList(po.getProjectIds()),
                toLongList(po.getMonitorIds()),
                po.getReadFlag(),
                po.getSortOrder(),
                po.getCreateBy(),
                po.getCreateTime(),
                po.getUpdateBy(),
                po.getUpdateTime()
        );
    }
}