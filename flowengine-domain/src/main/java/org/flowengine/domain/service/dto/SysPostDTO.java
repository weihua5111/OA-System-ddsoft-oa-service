package org.flowengine.domain.service.dto;

/**
 * 系统岗位 DTO
 *
 * @author 陈伟华
 * @since 2026-04-09
 */
public class SysPostDTO {

    private Long postId;
    private Long deptId;
    private String postCode;
    private String postName;
    private String postCategory;
    private String status;

    public Long getPostId() { return postId; }
    public void setPostId(Long postId) { this.postId = postId; }
    public Long getDeptId() { return deptId; }
    public void setDeptId(Long deptId) { this.deptId = deptId; }
    public String getPostCode() { return postCode; }
    public void setPostCode(String postCode) { this.postCode = postCode; }
    public String getPostName() { return postName; }
    public void setPostName(String postName) { this.postName = postName; }
    public String getPostCategory() { return postCategory; }
    public void setPostCategory(String postCategory) { this.postCategory = postCategory; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
}
