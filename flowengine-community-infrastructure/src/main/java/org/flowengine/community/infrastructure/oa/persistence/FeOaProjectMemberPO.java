package org.flowengine.community.infrastructure.oa.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serial;
import java.time.LocalDateTime;

/**
 * OA项目成员PO
 */
@Data
@TableName("fe_oa_project_member")
public class FeOaProjectMemberPO {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_UUID)
    private String id;

    @TableField("project_id")
    private String projectId;

    @TableField("user_id")
    private String userId;

    @TableField("user_name")
    private String userName;

    @TableField("user_image")
    private String userImage;

    @TableField("user_photo")
    private String userPhoto;

    @TableField("dept_id")
    private String deptId;

    @TableField("dept_name")
    private String deptName;

    @TableField("role")
    private String role;

    @TableField("type")
    private String type;

    @TableField("stage_id")
    private String stageId;

    @TableField("role_name")
    private String roleName;

    @TableField("join_time")
    private LocalDateTime joinTime;

    @TableField("sort")
    private Integer sort;

    @TableField("is_leave")
    private String isLeave;

    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
    private String delFlag;
    private String remark;
}
