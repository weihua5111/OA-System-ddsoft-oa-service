package org.flowengine.crm.api.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 导入模板的一列描述（BP-06）。
 *
 * @param header   表头名
 * @param field    业务字段名
 * @param required 是否必填
 */
@Data
@Schema(description = "导入模板列")
public class CrmImportColumnVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "表头名")
    private String header;

    @Schema(description = "业务字段名")
    private String field;

    @Schema(description = "是否必填")
    private Boolean required;
}
