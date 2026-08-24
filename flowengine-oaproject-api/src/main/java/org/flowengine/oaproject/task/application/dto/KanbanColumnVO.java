package org.flowengine.oaproject.task.application.dto;

import java.util.List;

/**
 * 看板列 DTO
 *
 * @author 陈伟华
 * @since JDK 25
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