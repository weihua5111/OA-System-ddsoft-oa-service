package org.flowengine.workflow.application.workflow.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 台账配置DTO
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "台账配置")
public class FlowLedgerConfigDTO {
    @Schema(description = "配置ID")
    private String configId;

    @Schema(description = "流程ID")
    private String flowId;

    @Schema(description = "流程版本号：配置按 (flowId, procVersion) 唯一，必填且 >= 1")
    private Integer procVersion;

    @Schema(description = "流程名称")
    private String flowName;

    @Schema(description = "名称")
    private String name;

    @Schema(description = "数据源类型")
    private Integer dataSourceType;

    @Schema(description = "数据源")
    private String dataSource;

    @Schema(description = "字段映射")
    private String fieldMapping;

    @Schema(description = "台账页面URL")
    private String url;

    @Schema(description = "台账URL")
    private String ledgerUrl;

    @Schema(description = "是否启用")
    private Integer enabled;

    @Schema(description = "默认每页条数")
    private Integer pageSize;

    @Schema(description = "可查看全部数据人员")
    private String viewAllUsers;

    @Schema(description = "可导出全部数据人员")
    private String exportAllUsers;

    @Schema(description = "列配置")
    private List<FlowLedgerColumnDTO> columns;
}
