package org.flowengine.form.application.formmarket.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 在线表单设计DTO
 */
@Data
@Schema(description = "在线表单设计DTO")
public class OnlineFormDesignDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "设计内容(JSON)")
    private String designContent;

    @Schema(description = "Schema内容(JSON)")
    private String schemaContent;
}
