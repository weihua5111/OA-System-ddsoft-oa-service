package org.flowengine.admin.web.personnel.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Data;
import org.flowengine.admin.domain.model.personnel.entity.EmployeePO;

import java.io.Serial;
import java.io.Serializable;

/**
 * 员工档案查询请求 DTO
 *
 * @author 陈伟华
 */
@Data
@Schema(description = "员工档案查询请求")
public class EmployeeQueryDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "关键词搜索（姓名/工号/手机号）")
    private String keyword;

    @Schema(description = "部门ID")
    private Long departmentId;

    @Schema(description = "在职状态: 0-离职 1-在职 2-停薪 3-离退 4-实习")
    private String onJobStatus;

    @Schema(description = "合同类型")
    private String contractType;

    @Schema(description = "用户类型: 1-正式 2-临时 3-外包 4-外派")
    private String userType;

    @Schema(description = "学历")
    private String education;

    @Schema(description = "入职日期开始")
    private String entryDateStart;

    @Schema(description = "入职日期结束")
    private String entryDateEnd;

    @Schema(description = "页码", example = "1")
    @Min(1)
    private Integer pageNum = 1;

    @Schema(description = "每页条数", example = "10")
    @Min(1)
    @Max(100)
    private Integer pageSize = 10;

    @Schema(description = "排序字段")
    private String orderBy = "createTime";

    @Schema(description = "排序方向: asc/desc")
    private String sortDirection = "desc";
}
