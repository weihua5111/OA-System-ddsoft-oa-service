package org.flowengine.admin.application.oa.project.dto;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 项目成员DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
public class ProjectMemberDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 成员ID */
    private String id;

    /** 用户ID */
    private String userId;

    /** 用户名称 */
    private String userName;

    /** 用户头像 */
    private String userImage;

    /** 部门ID */
    private String deptId;

    /** 部门名称 */
    private String deptName;

    /** 角色 */
    private String role;

    /** 角色名称 */
    private String roleName;

    /** 是否离开 */
    private String isLeave;

    /** 排序 */
    private Integer sort;

    /** 加入时间 */
    private String joinTime;
}
