package org.flowengine.application.dept.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 20260324-陈伟华-新增：部门响应 DTO
 *
 * @author ChenWeihua
 */
@Schema(description = "部门响应")
@Data
@Builder
public class DeptResponse {

    @Schema(description = "部门ID")
    private Long deptId;

    @Schema(description = "租户ID")
    private String tenantId;

    @Schema(description = "父部门ID")
    private Long parentId;

    @Schema(description = "祖级列表")
    private String ancestors;

    @Schema(description = "部门名称")
    private String deptName;

    @Schema(description = "部门类别")
    private String deptCategory;

    @Schema(description = "部门类别描述")
    private String deptCategoryName;

    @Schema(description = "显示顺序")
    private Integer orderNum;

    @Schema(description = "负责人ID")
    private Long leader;

    @Schema(description = "负责人姓名")
    private String leaderName;

    @Schema(description = "联系电话")
    private String phone;

    @Schema(description = "邮箱")
    private String email;

    @Schema(description = "部门状态（0=正常, 1=停用）")
    private String status;

    @Schema(description = "部门状态描述")
    private String statusName;

    @Schema(description = "子部门")
    private List<DeptResponse> children;

    @Schema(description = "创建时间")
    private LocalDateTime createTime;

    @Schema(description = "更新时间")
    private LocalDateTime updateTime;
}
