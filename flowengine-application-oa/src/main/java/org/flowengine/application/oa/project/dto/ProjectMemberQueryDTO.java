package org.flowengine.application.oa.project.dto;

import java.io.Serializable;
import java.util.Objects;

/**
 * 项目成员查询DTO
 */
public class ProjectMemberQueryDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 项目ID */
    private String projectId;

    /** 角色 */
    private String role;

    /** 是否包含已离开成员 */
    private Boolean includeLeft = false;

    public ProjectMemberQueryDTO() {}

    public String getProjectId() { return projectId; }
    public void setProjectId(String projectId) { this.projectId = projectId; }

    public String getRole() { return role; }
    public void setRole(String role) { this.role = role; }

    public Boolean getIncludeLeft() { return includeLeft; }
    public void setIncludeLeft(Boolean includeLeft) { this.includeLeft = includeLeft; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        ProjectMemberQueryDTO that = (ProjectMemberQueryDTO) o;
        return Objects.equals(projectId, that.projectId) && Objects.equals(role, that.role);
    }

    @Override
    public int hashCode() {
        return Objects.hash(projectId, role);
    }

    @Override
    public String toString() {
        return "ProjectMemberQueryDTO{" +
                "projectId='" + projectId + '\'' +
                ", role='" + role + '\'' +
                ", includeLeft=" + includeLeft +
                '}';
    }
}
