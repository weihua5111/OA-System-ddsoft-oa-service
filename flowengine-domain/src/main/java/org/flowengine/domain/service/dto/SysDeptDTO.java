package org.flowengine.domain.service.dto;

/**
 * 系统部门 DTO
 *
 * @author 陈伟华
 * @since 2026-04-09
 */
public class SysDeptDTO {

    private Long deptId;
    private Long parentId;
    private String deptName;
    private String deptCategory;
    private String ancestors;
    private String status;

    public Long getDeptId() { return deptId; }
    public void setDeptId(Long deptId) { this.deptId = deptId; }
    public Long getParentId() { return parentId; }
    public void setParentId(Long parentId) { this.parentId = parentId; }
    public String getDeptName() { return deptName; }
    public void setDeptName(String deptName) { this.deptName = deptName; }
    public String getDeptCategory() { return deptCategory; }
    public void setDeptCategory(String deptCategory) { this.deptCategory = deptCategory; }
    public String getAncestors() { return ancestors; }
    public void setAncestors(String ancestors) { this.ancestors = ancestors; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
}
