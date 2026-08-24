package org.flowengine.workflow.application.form.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 字典项DTO
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
@Builder
@Schema(description = "字典项")
public class DicItemDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "字典项标签")
    private String label;

    @Schema(description = "字典项值")
    private String value;

    @Schema(description = "是否默认选中")
    private Boolean selected;
}
