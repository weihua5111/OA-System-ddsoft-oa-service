package org.flowengine.workflow.application.workflow.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

/**
 * 前端兼容的台账配置保存请求
 * 用于接收旧版前端传递的参数（procId/stepId/modelId/pageSize等）
 */
@Data
@Schema(description = "前端兼容台账配置保存请求")
public class FlowLedgerSaveRequestDTO {
    @Schema(description = "配置ID")
    private String configId;

    @Schema(description = "流程定义ID（兼容旧版前端）")
    private String procId;

    @Schema(description = "步骤ID（兼容旧版前端）")
    private String stepId;

    @Schema(description = "模型ID（兼容旧版前端）")
    private String modelId;

    @Schema(description = "流程ID")
    private String flowId;

    @Schema(description = "流程版本号：配置按 (flowId, procVersion) 唯一，必填且 >= 1")
    private Integer procVersion;

    @Schema(description = "默认每页条数")
    private Integer pageSize;

    @Schema(description = "可查看全部数据人员")
    private String viewAllUsers;

    @Schema(description = "可导出全部数据人员")
    private String exportAllUsers;

    @Schema(description = "列配置列表")
    private List<LedgerColumnRequestDTO> columns;

    /**
     * 获取有效的流程ID
     */
    public String getEffectiveFlowId() {
        if (flowId != null && !flowId.isBlank()) {
            return flowId;
        }
        if (procId != null && !procId.isBlank()) {
            return procId;
        }
        return null;
    }

    /**
     * 转换为 FlowLedgerConfigDTO
     */
    public FlowLedgerConfigDTO toConfigDTO() {
        FlowLedgerConfigDTO dto = new FlowLedgerConfigDTO();
        dto.setConfigId(this.configId);
        dto.setFlowId(this.getEffectiveFlowId());
        dto.setProcVersion(this.procVersion);
        dto.setPageSize(this.pageSize);
        dto.setViewAllUsers(this.viewAllUsers);
        dto.setExportAllUsers(this.exportAllUsers);
        
        if (this.columns != null) {
            List<FlowLedgerColumnDTO> columnDTOs = this.columns.stream()
                    .map(LedgerColumnRequestDTO::toColumnDTO)
                    .toList();
            dto.setColumns(columnDTOs);
        }
        
        return dto;
    }
}
