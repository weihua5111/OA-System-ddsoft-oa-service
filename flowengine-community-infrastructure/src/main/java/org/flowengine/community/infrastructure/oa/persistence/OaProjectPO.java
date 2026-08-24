package org.flowengine.community.infrastructure.oa.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serial;
import java.time.LocalDateTime;

/**
 * OA项目PO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("oa_project")
@KeySequence("oa_project_seq")
public class OaProjectPO extends OaBasePO {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 项目名称 */
    @TableField("name")
    private String name;

    /** 项目描述 */
    @TableField("description")
    private String description;

    /** 项目状态: planning/inProgress/completed/suspended */
    @TableField("status")
    private String status;

    /** 开始日期 */
    @TableField("start_date")
    private LocalDateTime startDate;

    /** 结束日期 */
    @TableField("end_date")
    private LocalDateTime endDate;

    /** 项目负责人ID */
    @TableField("leader_id")
    private String leaderId;

    /** 项目负责人名称 */
    @TableField("leader_name")
    private String leaderName;

    /** 项目负责人头像 */
    @TableField("leader_photo")
    private String leaderPhoto;

    /** 成员数量 */
    @TableField("member_count")
    private Integer memberCount;

    /** 任务数量 */
    @TableField("task_count")
    private Integer taskCount;

    /** 排序 */
    @TableField("sort")
    private Integer sort;
}
