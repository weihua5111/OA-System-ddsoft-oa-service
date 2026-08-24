package org.flowengine.bi.application.query.dto;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 项目统计查询条件DTO
 * <p>
 * 封装项目统计查询的动态筛选条件，用于 BI 层向业务 Mapper 传递过滤参数。
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
public class ProjectStatQueryDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 项目状态（精确匹配） */
    private Integer status;

    /** 项目负责人ID */
    private Long leaderId;

    /** 所属部门ID */
    private Long deptId;

    /** 创建时间（起） */
    private LocalDateTime createTimeFrom;

    /** 创建时间（止） */
    private LocalDateTime createTimeTo;

    /** 截止时间（起） */
    private LocalDateTime endTimeFrom;

    /** 截止时间（止） */
    private LocalDateTime endTimeTo;

    /** 是否延期（true-仅延期，false-仅未延期，null-全部） */
    private Boolean delayed;

    /** 是否已完成（默认全部，true-已完成，false-未完成） */
    private Boolean completed;

    /** 时间维度: day/week/month/year（用于趋势查询） */
    private String timeType;

    /** 排名数量上限（默认20） */
    private Integer limit;

    /** 部门ID列表（IN查询） */
    private java.util.List<Long> deptIds;
}
