package org.flowengine.admin.application.oa.project.dto;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * 看板列DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
public class KanbanColumnDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 列ID */
    private String id;

    /** 列名称 */
    private String name;

    /** 列类型 */
    private String type;

    /** 排序 */
    private Integer sort;

    /** 任务列表 */
    private List<TaskItemDTO> tasks;

    /** 任务数量 */
    private Integer taskCount;
}
