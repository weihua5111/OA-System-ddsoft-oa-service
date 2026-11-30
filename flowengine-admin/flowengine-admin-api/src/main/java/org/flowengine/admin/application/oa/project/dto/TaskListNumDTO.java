package org.flowengine.admin.application.oa.project.dto;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 任务日历数量DTO
 *
 */
@Data
public class TaskListNumDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 年份 */
    private Integer year;

    /** 月份 */
    private Integer month;

    /** 项目ID */
    private String projectId;
}
