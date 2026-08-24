package org.flowengine.workflow.application.workflow.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import lombok.Builder;

import java.io.Serializable;
import java.util.List;

/**
 * 机构/部门分组VO - 对应前端 officeGroup 结构
 * 用于按部门/机构分组显示用户列表
 */
@Data
@Builder
@Schema(description = "机构分组信息")
public class OfficeGroupVO implements Serializable {

    private static final long serialVersionUID = 1L;

    @Schema(description = "机构/部门ID")
    private String id;

    @Schema(description = "机构/部门名称")
    private String name;

    @Schema(description = "机构/部门类型: dept-部门, role-角色, position-职位, custom-自定义")
    private String type;

    @Schema(description = "父级ID")
    private String parentId;

    @Schema(description = "排序号")
    private Integer orderNum;

    @Schema(description = "子级用户列表")
    private List<StepUserVO> childUser;
}
