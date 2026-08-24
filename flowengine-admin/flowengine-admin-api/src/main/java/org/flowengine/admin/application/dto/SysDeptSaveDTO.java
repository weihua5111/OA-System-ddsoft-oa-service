package org.flowengine.admin.application.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 部门保存/更新DTO
 */
@Data
@Schema(description = "部门保存/更新DTO")
public class SysDeptSaveDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long deptId;

    @NotBlank(message = "部门名称不能为空")
    @Size(min = 1, max = 50, message = "部门名称长度必须在1-50之间")
    private String deptName;

    private Long parentId;
    private Integer orderNum;
    private String leader;
    private String phone;
    private String email;
    private String status;
    private Long areaId;
    private String deptCode;
    private String deptType;
    private String deptGrade;
    private String address;
    private String zipCode;
    private String fax;
    private String useable;
    private Long primaryPersonId;
    private Long deputyPersonId;
    private String receiver;
    private String isPartyDept;
    private String copyTitle;
    private String remark;
}
