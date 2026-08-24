package org.flowengine.admin.application.oa.project.dto;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 前端待办统计VO
 * 与前端 home.ts BacklogStatistics 接口对齐
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
public class BacklogStatisticsVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Integer total;
    private Integer pending;
    private Integer processing;
    private Integer completed;
}
