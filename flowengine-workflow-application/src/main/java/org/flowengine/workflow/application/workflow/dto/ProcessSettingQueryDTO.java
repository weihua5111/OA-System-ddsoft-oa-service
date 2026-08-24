package org.flowengine.workflow.application.workflow.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 流程设置查询DTO
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Schema(description = "流程设置查询参数")
public class ProcessSettingQueryDTO {
    @Schema(description = "设置ID")
    private Long id;

    @Schema(description = "流程定义Key")
    private String procDefKey;

    @Schema(description = "设置类型: timeout-超时设置, reminder-催办设置, copy-抄送设置, sign-签收设置")
    private String settingType;

    @Schema(description = "设置Key")
    private String settingKey;

    @Schema(description = "状态: 0-禁用, 1-启用")
    private Integer status;

    @Schema(description = "页码")
    private Integer pageNum;

    @Schema(description = "每页数量")
    private Integer pageSize;

    public ProcessSettingQueryDTO() {
        this.pageNum = 1;
        this.pageSize = 20;
    }

    public ProcessSettingQueryDTO(Long id, String procDefKey, String settingType, String settingKey,
                                  Integer status, Integer pageNum, Integer pageSize) {
        this.id = id;
        this.procDefKey = procDefKey;
        this.settingType = settingType;
        this.settingKey = settingKey;
        this.status = status;
        this.pageNum = pageNum != null ? pageNum : 1;
        this.pageSize = pageSize != null ? Math.min(pageSize, 100) : 20;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getProcDefKey() { return procDefKey; }
    public void setProcDefKey(String procDefKey) { this.procDefKey = procDefKey; }
    public String getSettingType() { return settingType; }
    public void setSettingType(String settingType) { this.settingType = settingType; }
    public String getSettingKey() { return settingKey; }
    public void setSettingKey(String settingKey) { this.settingKey = settingKey; }
    public Integer getStatus() { return status; }
    public void setStatus(Integer status) { this.status = status; }
    public Integer getPageNum() { return pageNum; }
    public void setPageNum(Integer pageNum) { this.pageNum = pageNum; }
    public Integer getPageSize() { return pageSize; }
    public void setPageSize(Integer pageSize) { this.pageSize = pageSize; }
}
