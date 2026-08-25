package org.flowengine.filemanager.application.filemanager.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Data;

/**
 * 20260408-文件库查询 DTO
 * 用于文件库列表的分页查询和条件筛选
 *
 * @author weihua
 */
@Schema(description = "文件库查询请求")
@Data
public class FeFileLibraryQueryDTO {

    @Schema(description = "文库名称(模糊搜索)")
    private String libraryName;

    @Schema(description = "文库类型: personal-个人, department-部门, enterprise-企业")
    private String libraryType;

    @Schema(description = "是否公开: 0-私有, 1-公开")
    private String isPublic;

    @Schema(description = "状态: 0-禁用, 1-启用")
    private String status;

    @Schema(description = "创建者ID")
    private String createBy;

    @Min(value = 1, message = "页码必须大于0")
    @Schema(description = "页码")
    private Integer pageNo;

    @Min(value = 1, message = "每页条数必须大于0")
    @Max(value = 100, message = "每页条数不能超过100")
    @Schema(description = "每页条数")
    private Integer pageSize;

    @Schema(description = "排序字段")
    private String orderBy;

    @Schema(description = "排序方向: asc-升序, desc-降序")
    private String sortDirection;

    public FeFileLibraryQueryDTO() {
        this.pageNo = 1;
        this.pageSize = 12;
        this.sortDirection = "desc";
    }

    public Integer getPageNo() {
        return pageNo != null && pageNo >= 1 ? pageNo : 1;
    }

    public void setPageNo(Integer pageNo) {
        this.pageNo = pageNo;
    }

    public Integer getPageSize() {
        return pageSize != null && pageSize >= 1 ? Math.min(pageSize, 100) : 12;
    }

    public void setPageSize(Integer pageSize) {
        this.pageSize = pageSize;
    }
}
