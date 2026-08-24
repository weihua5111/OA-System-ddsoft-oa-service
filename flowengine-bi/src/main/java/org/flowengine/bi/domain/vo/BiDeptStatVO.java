package org.flowengine.bi.domain.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * BI部门统计视图对象
 * <p>
 * 与业务模块解耦的聚合视图
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
public class BiDeptStatVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 部门ID */
    private Long deptId;

    /** 部门名称 */
    private String deptName;

    /** 上级部门ID */
    private Long parentId;

    /** 上级部门名称 */
    private String parentName;

    /** 统计数量 */
    private Long count;

    /** 占比(%) */
    private Double percentage;

    /** 环比增长(%) */
    private Double chainGrowth;

    /** 同比增长(%) */
    private Double yearOnYearGrowth;

    /** 子部门数量 */
    private Integer childCount;

    /** 成员数量 */
    private Integer memberCount;

    /** 在办任务数 */
    private Long todoTaskCount;

    /** 已完成任务数 */
    private Long completedTaskCount;

    /** 超期任务数 */
    private Long overdueTaskCount;

    /** 完成率(%) */
    private Double completionRate;

    /** 负载等级: low/normal/high/critical */
    private String workloadLevel;

    /** 排名 */
    private Integer rank;
}
