package org.flowengine.form.application.formmarket.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 在线表单设计VO
 */
@Data
@Schema(description = "在线表单设计VO")
public class OnlineFormDesignVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "表单ID")
    private String formId;

    @Schema(description = "设计内容(JSON)")
    private String designContent;

    @Schema(description = "Schema内容(JSON)")
    private String schemaContent;
}
