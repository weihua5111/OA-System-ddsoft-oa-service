package org.flowengine.admin.application.oa.project.dto;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * 看板数据DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
public class KanbanBoardDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 项目ID */
    private String projectId;

    /** 项目名称 */
    private String projectName;

    /** 看板列 */
    private List<KanbanColumnDTO> columns;
}
