package org.flowengine.admin.application.portal.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * 项目概览VO
 */
@Data
public class ProjectOverviewVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 项目总数 */
    private Integer totalCount;

    /** 进行中数量 */
    private Integer inProgressCount;

    /** 已完成数量 */
    private Integer completedCount;

    /** 逾期数量 */
    private Integer overdueCount;

    /** 项目列表 */
    private List<ProjectItemVO> projects;

    /** 项目统计百分比 */
    private List<ProjectPercentVO> percentages;
}
