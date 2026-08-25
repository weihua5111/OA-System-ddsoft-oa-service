package org.flowengine.oaproject.task.application.dto;

import java.util.List;

/**
 * 任务树节点 DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
public record TaskTreeVO(
        Long id,
        String title,
        Integer status,
        String statusName,
        Long ownerId,
        Integer progress,
        List<TaskTreeVO> children
) {

    /** 兼容旧构造：叶子节点 */
    public TaskTreeVO(Long id, String title) {
        this(id, title, null, null, null, null, List.of());
    }
}