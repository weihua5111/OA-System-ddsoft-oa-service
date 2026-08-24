package org.flowengine.application.form.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.io.Serializable;

/**
 * 20260328-陈伟华-表单权限 DTO
 * 用于表单权限管理
 *
 * @author 陈伟华
 */
@Schema(description = "表单权限")
public class FormPermissionDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "表单ID")
    private Integer formId;

    @Schema(description = "用户ID列表（逗号分隔）")
    private String userList;

    @Schema(description = "部门ID列表（逗号分隔）")
    private String deptList;

    @Schema(description = "角色ID列表（逗号分隔）")
    private String roleList;

    @Schema(description = "选择部门列表")
    private String selectDeptList;

    @Schema(description = "责任人")
    private String personResponsible;

    @Schema(description = "责任部门")
    private String responsibleDepartment;

    @Schema(description = "是否导出")
    private String exportUserList;

    public FormPermissionDTO() {}

    public Integer getFormId() { return formId; }
    public void setFormId(Integer formId) { this.formId = formId; }

    public String getUserList() { return userList; }
    public void setUserList(String userList) { this.userList = userList; }

    public String getDeptList() { return deptList; }
    public void setDeptList(String deptList) { this.deptList = deptList; }

    public String getRoleList() { return roleList; }
    public void setRoleList(String roleList) { this.roleList = roleList; }

    public String getSelectDeptList() { return selectDeptList; }
    public void setSelectDeptList(String selectDeptList) { this.selectDeptList = selectDeptList; }

    public String getPersonResponsible() { return personResponsible; }
    public void setPersonResponsible(String personResponsible) { this.personResponsible = personResponsible; }

    public String getResponsibleDepartment() { return responsibleDepartment; }
    public void setResponsibleDepartment(String responsibleDepartment) { this.responsibleDepartment = responsibleDepartment; }

    public String getExportUserList() { return exportUserList; }
    public void setExportUserList(String exportUserList) { this.exportUserList = exportUserList; }
}