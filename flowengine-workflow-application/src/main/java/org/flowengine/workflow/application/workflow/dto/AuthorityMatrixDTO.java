package org.flowengine.workflow.application.workflow.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

/**
 * 权限矩阵DTO - 一次性返回当前 Tab 下的人员/部门/岗位/角色四类权限，互不污染
 */
@Data
@Schema(description = "权限矩阵")
public class AuthorityMatrixDTO {
    @Schema(description = "人员权限列表")
    private List<ProcessAuthorityDTO> userList;
    @Schema(description = "部门权限列表")
    private List<ProcessAuthorityDTO> deptList;
    @Schema(description = "岗位权限列表")
    private List<ProcessAuthorityDTO> postList;
    @Schema(description = "角色权限列表")
    private List<ProcessAuthorityDTO> roleList;
}
