package org.flowengine.admin.facade.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 员工查询DTO
 *
 * @author ChenWeihua
 */
@Schema(description = "员工查询条件")
public class EmployeeQueryDTO {

    @Schema(description = "关键字（昵称/工号/手机号）")
    private String keyword;

    @Schema(description = "部门ID")
    private Long departmentId;

    @Schema(description = "在职状态")
    private String onJobStatus;

    @Schema(description = "用户类型")
    private String userType;

    @Schema(description = "页码")
    private Integer pageNo;

    @Schema(description = "每页条数")
    private Integer pageSize;

    public EmployeeQueryDTO() {
        if (pageNo == null) pageNo = 1;
        if (pageSize == null) pageSize = 20;
    }

    public String getKeyword() { return keyword; }
    public void setKeyword(String keyword) { this.keyword = keyword; }

    public Long getDepartmentId() { return departmentId; }
    public void setDepartmentId(Long departmentId) { this.departmentId = departmentId; }

    public String getOnJobStatus() { return onJobStatus; }
    public void setOnJobStatus(String onJobStatus) { this.onJobStatus = onJobStatus; }

    public String getUserType() { return userType; }
    public void setUserType(String userType) { this.userType = userType; }

    public Integer getPageNo() { return pageNo != null ? pageNo : 1; }
    public void setPageNo(Integer pageNo) {
        this.pageNo = pageNo;
        if (pageNo == null) pageNo = 1;
    }

    public Integer getPageSize() { return pageSize != null ? pageSize : 20; }
    public void setPageSize(Integer pageSize) {
        this.pageSize = pageSize;
        if (pageSize == null) pageSize = 20;
    }

    /**
     * 分页偏移量，由 pageNo/pageSize 计算得出，供 Mapper 的 OFFSET 参数化绑定使用。
     * 20261017-安全整改（F-05）：Mapper 不再用 ${} 做 OGNL 运算。
     */
    @Schema(description = "分页偏移量(内部计算)", hidden = true)
    @com.fasterxml.jackson.annotation.JsonIgnore
    private Integer offset;

    public Integer getOffset() {
        if (offset != null) {
            return offset;
        }
        Integer no = getPageNo();
        Integer size = getPageSize();
        if (no == null || size == null) {
            return 0;
        }
        return Math.max(0, (no - 1) * size);
    }
}
