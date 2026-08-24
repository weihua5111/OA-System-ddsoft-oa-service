package org.flowengine.admin.application.business.special.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * 专题查询 DTO
 *
 * @author 陈伟华
 */
@Data
@Schema(description = "专题查询DTO")
public class SpecialQueryDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "专题类型: service-服务专题, work-办事专题, app-应用专题")
    private String specialType;

    @Schema(description = "分类编码")
    private String classifyCode;

    @Schema(description = "专题名称（模糊查询）")
    private String name;

    @Schema(description = "状态")
    private String status;

    @Schema(description = "审核状态: pending-待审核, approved-已通过, rejected-已拒绝")
    private String auditStatus;

    @Schema(description = "页码")
    private Integer pageNo = 1;

    @Schema(description = "每页条数")
    private Integer pageSize = 10;

    @Schema(description = "是否需要关联数据")
    private Boolean withRelations = true;

    @Schema(description = "当前用户ID（用于权限过滤）")
    private Long currentUserId;

    @Schema(description = "当前用户部门ID（用于权限过滤）")
    private Long currentDeptId;

    @Schema(description = "当前用户角色ID列表（用于权限过滤）")
    private List<Long> currentRoleIds;
}
