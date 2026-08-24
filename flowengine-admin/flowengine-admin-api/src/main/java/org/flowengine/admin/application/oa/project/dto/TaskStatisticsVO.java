package org.flowengine.admin.application.oa.project.dto;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 前端任务统计VO
 * 与前端 home.ts TaskStatistics 接口对齐
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
public class TaskStatisticsVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Integer total;
    private Integer ongoing;
    private Integer overtime;
    private Integer completed;
}
