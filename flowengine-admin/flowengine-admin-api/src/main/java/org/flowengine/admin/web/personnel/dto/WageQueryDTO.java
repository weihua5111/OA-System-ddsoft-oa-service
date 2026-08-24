package org.flowengine.admin.web.personnel.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 工资单查询请求 DTO
 *
 * @author 陈伟华
 */
@Data
@Schema(description = "工资单查询请求")
public class WageQueryDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "关键词搜索")
    private String keyword;

    @Schema(description = "状态: 0-草稿 1-已发布")
    private String status;

    @Schema(description = "工资月份开始(YYYY-MM)")
    private String startMonth;

    @Schema(description = "工资月份结束(YYYY-MM)")
    private String endMonth;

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
