package org.flowengine.workflow.application.workflow.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 台账数据查询DTO
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "台账数据查询")
public class LedgerDataQueryDTO {
    /** 台账URL */
    @Schema(description = "台账URL")
    private String ledgerUrl;

    /** 当前用户ID */
    @Schema(description = "当前用户ID")
    private String userId;

    /** 是否导出全部 */
    @Schema(description = "是否导出全部")
    private Boolean exportAll;

    /** 页码 */
    @Schema(description = "页码")
    private Integer pageNum;

    /** 每页条数 */
    @Schema(description = "每页条数")
    private Integer pageSize;

    /** 查询参数JSON */
    @Schema(description = "查询参数JSON")
    private String params;
}
