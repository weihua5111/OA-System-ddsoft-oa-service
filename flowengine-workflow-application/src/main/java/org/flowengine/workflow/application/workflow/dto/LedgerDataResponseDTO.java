package org.flowengine.workflow.application.workflow.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;
import java.util.Map;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 台账数据响应DTO
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "台账数据响应")
public class LedgerDataResponseDTO {
    /** 总记录数 */
    @Schema(description = "总记录数")
    private Long total;

    /** 数据列表 */
    @Schema(description = "数据列表")
    private List<Map<String, Object>> list;

    /** 权限信息 */
    @Schema(description = "权限信息")
    private Map<String, Boolean> permission;

    /** 列配置 */
    @Schema(description = "列配置")
    private List<LedgerColumnDTO> columns;
}