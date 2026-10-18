package org.flowengine.admin.web.personnel.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 合同查询请求 DTO
 *
 * @author 陈伟华
 */
@Data
@Schema(description = "合同查询请求")
public class ContractQueryDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "关键词搜索（合同名称/员工姓名/工号）")
    private String keyword;

    @Schema(description = "合同名称")
    private String name;

    @Schema(description = "员工ID")
    private String employeeId;

    @Schema(description = "部门ID")
    private Long departmentId;

    @Schema(description = "岗位")
    private String post;

    @Schema(description = "合同类型: 1-固定期限 2-无固定期限 3-以完成一定工作为期限")
    private String type;

    @Schema(description = "状态: 0-草稿 1-待签署 2-已签署 3-执行中 4-已到期 5-已终止")
    private String status;

    @Schema(description = "合同开始日期开始")
    private String startDateStart;

    @Schema(description = "合同开始日期结束")
    private String startDateEnd;

    @Schema(description = "合同到期日期开始")
    private String endDateStart;

    @Schema(description = "合同到期日期结束")
    private String endDateEnd;

    @Schema(description = "年月筛选(YYYY-MM)")
    private String YM;

    @Schema(description = "页码", example = "1")
    @Min(1)
    private Integer pageNum = 1;

    @Schema(description = "每页条数", example = "10")
    @Min(1)
    @Max(100)
    private Integer pageSize = 10;

    /**
     * 分页偏移量，由 pageNum/pageSize 计算得出，供 Mapper 的 OFFSET 参数化绑定使用。
     * 20261017-安全整改（F-05）：Mapper 不再用 ${} 做 OGNL 运算，杜绝参数被当成 SQL 片段求值。
     */
    @Schema(description = "分页偏移量(内部计算)", hidden = true)
    @com.fasterxml.jackson.annotation.JsonIgnore
    private Integer offset;

    public Integer getOffset() {
        if (offset != null) {
            return offset;
        }
        if (pageNum == null || pageSize == null) {
            return 0;
        }
        return Math.max(0, (pageNum - 1) * pageSize);
    }

    @Schema(description = "排序字段")
    private String orderBy = "createTime";

    @Schema(description = "排序方向: asc/desc")
    private String sortDirection = "desc";
}
