package org.flowengine.community.infrastructure.oa.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serial;

/**
 * OA任务团队成员PO
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("fe_oa_task_team_worker")
@KeySequence("fe_oa_task_team_worker_seq")
public class OaTaskTeamWorkerPO extends OaBasePO {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableField("task_id")
    private String taskId;

    @TableField("user_id")
    private String userId;

    @TableField("user_name")
    private String userName;

    @TableField("user_photo")
    private String userPhoto;

    @TableField("dept_id")
    private String deptId;

    @TableField("dept_name")
    private String deptName;

    @TableField("worker_type")
    private String workerType;

    @TableField("role")
    private String role;

    @TableField("sort")
    private Integer sort;
}
