package org.flowengine.application.oa.milestone.dto;

import lombok.Data;
import java.io.Serializable;

/**
 * 里程碑查询DTO
 */
@Data
public class MilestoneQueryDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 页码 */
    private Integer pageNo = 1;

    /** 每页条数 */
    private Integer pageSize = 20;

    /** 关键词搜索 */
    private String keyword;

    /** 里程碑名称 */
    private String name;

    /** 项目ID */
    private String projectId;

    /** 状态(0-未开始 1-进行中 2-已完成 3-已取消) */
    private Integer status;

    /** 负责人ID */
    private String principal;

    /** 负责人姓名 */
    private String principalName;

    /** 开始时间 */
    private String startTime;

    /** 结束时间 */
    private String endTime;

    /** 开始年份 */
    private String startYear;

    /** 开始月份 */
    private String startMonth;

    /** 排序类型 */
    private String orderByType;

    /** 是否收藏 */
    private String favorites;
}
