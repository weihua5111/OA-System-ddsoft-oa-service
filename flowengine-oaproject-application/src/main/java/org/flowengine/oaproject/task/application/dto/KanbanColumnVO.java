package org.flowengine.oaproject.task.application.dto;

import java.util.List;

/**
 * 看板列 DTO
 *
 */
public record KanbanColumnVO(
        String code,
        String name,
        List<OaTaskVO> tasks
) {

    /** 兼容旧构造：列头 */
    public KanbanColumnVO(String code, String name) {
        this(code, name, List.of());
    }
}