package org.flowengine.workflow.application.workflow.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.Map;

/**
 * 流程定义查询DTO
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Schema(description = "流程定义查询参数")
public class ProcessDefineQueryDTO implements Serializable {
    private static final long serialVersionUID = 1L;

    @Schema(description = "流程定义Key")
    private String procDefKey;

    @Schema(description = "流程定义名称")
    private String procDefName;

    @Schema(description = "流程分类ID")
    private String categoryId;

    @Schema(description = "流程状态: 0-草稿, 1-已发布, 2-禁用")
    private Integer status;

    @Schema(description = "页码")
    private Integer pageNum;

    @Schema(description = "每页数量")
    private Integer pageSize;

    public ProcessDefineQueryDTO() {
        this.pageNum = 1;
        this.pageSize = 20;
    }

    public ProcessDefineQueryDTO(String procDefKey, String procDefName, String categoryId,
                                 Integer status, Integer pageNum, Integer pageSize) {
        this.procDefKey = procDefKey;
        this.procDefName = procDefName;
        this.categoryId = categoryId;
        this.status = status;
        this.pageNum = pageNum != null ? pageNum : 1;
        this.pageSize = pageSize != null ? Math.min(pageSize, 100) : 20;
    }

    public String getProcDefKey() { return procDefKey; }
    public void setProcDefKey(String procDefKey) { this.procDefKey = procDefKey; }
    public String getProcDefName() { return procDefName; }
    public void setProcDefName(String procDefName) { this.procDefName = procDefName; }
    public String getCategoryId() { return categoryId; }
    public void setCategoryId(String categoryId) { this.categoryId = categoryId; }
    public Integer getStatus() { return status; }
    public void setStatus(Integer status) { this.status = status; }
    public Integer getPageNum() { return pageNum; }
    public void setPageNum(Integer pageNum) { this.pageNum = pageNum; }
    public Integer getPageSize() { return pageSize; }
    public void setPageSize(Integer pageSize) { this.pageSize = pageSize; }
}