package org.flowengine.admin.application.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 用户分页查询DTO
 */
@Schema(description = "用户分页查询DTO")
public class SysUserPageDTO {

    @Schema(description = "页码")
    private Integer pageNum;

    @Schema(description = "每页数量")
    private Integer pageSize;

    @Schema(description = "用户名称")
    private String userName;

    @Schema(description = "用户昵称")
    private String nickName;

    @Schema(description = "状态:normal-正常,hidden-停用")
    private String status;

    @Schema(description = "部门ID")
    private Long deptId;

    @Schema(description = "手机号码")
    private String phonenumber;

    @Schema(description = "角色ID")
    private Long roleId;

    public SysUserPageDTO() {}

    public Integer getPageNum() { return pageNum; }
    public void setPageNum(Integer pageNum) { this.pageNum = pageNum; }

    public Integer getPageSize() { return pageSize; }
    public void setPageSize(Integer pageSize) { this.pageSize = pageSize; }

    public String getUserName() { return userName; }
    public void setUserName(String userName) { this.userName = userName; }

    public String getNickName() { return nickName; }
    public void setNickName(String nickName) { this.nickName = nickName; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public Long getDeptId() { return deptId; }
    public void setDeptId(Long deptId) { this.deptId = deptId; }

    public String getPhonenumber() { return phonenumber; }
    public void setPhonenumber(String phonenumber) { this.phonenumber = phonenumber; }

    public Long getRoleId() { return roleId; }
    public void setRoleId(Long roleId) { this.roleId = roleId; }
}
