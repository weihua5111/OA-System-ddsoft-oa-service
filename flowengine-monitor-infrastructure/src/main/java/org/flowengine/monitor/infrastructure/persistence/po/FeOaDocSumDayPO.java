package org.flowengine.monitor.infrastructure.persistence.po;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 日工作纪实实体
 *
 * @author 陈伟华
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("fe_oa_doc_sum_day")
public class FeOaDocSumDayPO extends BaseEntityPO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 主键ID */
    @TableId(type = IdType.ASSIGN_UUID)
    private String id;

    /** 用户ID */
    private Long userId;

    /** 用户名 */
    private String userName;

    /** 部门ID */
    private Long deptId;

    /** 部门名称 */
    private String deptName;

    /** 工作日期 */
    private LocalDate workDate;

    /** 今日完成工作 */
    private String completedWork;

    /** 明日工作计划 */
    private String tomorrowPlan;

    /** 今日问题/心得 */
    private String problems;

    /** 备注 */
    private String remarks;

    /** 状态(0-草稿 1-已提交) */
    private Integer status;

    /** 提交时间 */
    private LocalDateTime submitTime;
}
