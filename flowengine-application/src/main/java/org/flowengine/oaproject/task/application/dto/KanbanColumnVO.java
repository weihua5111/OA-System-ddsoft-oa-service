package org.flowengine.oaproject.task.application.dto;

import java.io.Serializable;
import java.util.List;

import org.flowengine.oaproject.task.application.dto.OaTaskVO;

/**
 * 看板列VO
 *
 * @author 陈伟华
 * @since JDK 25
 */
public record KanbanColumnVO(
    String status,
    String statusName,
    int count,
    List<OaTaskVO> tasks
) implements Serializable {
}
