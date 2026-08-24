package org.flowengine.application.oa.project.dto;

import java.io.Serializable;
import java.util.Objects;

/**
 * 项目成员DTO
 */
public class ProjectMemberDTO implements Serializable {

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

    /** 角色(manager-负责人, member-成员, viewer-观察者) */
    private String role;

    /** 角色名称 */
    private String roleName;

    /** 加入时间 */
    private String joinTime;

    /** 是否离开 */
    private String isLeave;

    /** 排序号 */
    private Integer sort;

    public ProjectMemberDTO() {}

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getUserId() { return userId; }
    public void setUserId(String userId) { this.userId = userId; }

    public String getUserName() { return userName; }
    public void setUserName(String userName) { this.userName = userName; }

    public String getUserImage() { return userImage; }
    public void setUserImage(String userImage) { this.userImage = userImage; }

    public String getDeptId() { return deptId; }
    public void setDeptId(String deptId) { this.deptId = deptId; }

    public String getDeptName() { return deptName; }
    public void setDeptName(String deptName) { this.deptName = deptName; }

    public String getRole() { return role; }
    public void setRole(String role) { this.role = role; }

    public String getRoleName() { return roleName; }
    public void setRoleName(String roleName) { this.roleName = roleName; }

    public String getJoinTime() { return joinTime; }
    public void setJoinTime(String joinTime) { this.joinTime = joinTime; }

    public String getIsLeave() { return isLeave; }
    public void setIsLeave(String isLeave) { this.isLeave = isLeave; }

    public Integer getSort() { return sort; }
    public void setSort(Integer sort) { this.sort = sort; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        ProjectMemberDTO that = (ProjectMemberDTO) o;
        return Objects.equals(id, that.id) && Objects.equals(userId, that.userId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, userId);
    }

    @Override
    public String toString() {
        return "ProjectMemberDTO{" +
                "id='" + id + '\'' +
                ", userId='" + userId + '\'' +
                ", userName='" + userName + '\'' +
                ", role='" + role + '\'' +
                '}';
    }
}
