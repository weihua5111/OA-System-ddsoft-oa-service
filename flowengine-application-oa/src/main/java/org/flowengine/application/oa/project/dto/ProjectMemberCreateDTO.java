package org.flowengine.application.oa.project.dto;

import java.io.Serializable;
import java.util.Objects;

/**
 * 项目成员创建DTO
 */
public class ProjectMemberCreateDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    private String projectId;
    private Long userId;
    private String userName;
    private String userImage;
    private Long deptId;
    private String deptName;
    private String role;
    private String roleName;

    public ProjectMemberCreateDTO() {}

    public String getProjectId() { return projectId; }
    public void setProjectId(String projectId) { this.projectId = projectId; }

    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }

    public String getUserName() { return userName; }
    public void setUserName(String userName) { this.userName = userName; }

    public String getUserImage() { return userImage; }
    public void setUserImage(String userImage) { this.userImage = userImage; }

    public Long getDeptId() { return deptId; }
    public void setDeptId(Long deptId) { this.deptId = deptId; }

    public String getDeptName() { return deptName; }
    public void setDeptName(String deptName) { this.deptName = deptName; }

    public String getRole() { return role; }
    public void setRole(String role) { this.role = role; }

    public String getRoleName() { return roleName; }
    public void setRoleName(String roleName) { this.roleName = roleName; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        ProjectMemberCreateDTO that = (ProjectMemberCreateDTO) o;
        return Objects.equals(userId, that.userId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(userId);
    }

    @Override
    public String toString() {
        return "ProjectMemberCreateDTO{" +
                "projectId='" + projectId + '\'' +
                ", userId=" + userId +
                ", userName='" + userName + '\'' +
                ", role='" + role + '\'' +
                ", roleName='" + roleName + '\'' +
                '}';
    }
}
