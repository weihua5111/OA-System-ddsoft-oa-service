package org.flowengine.application.business.domain.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 字典DTO
 *
 * @author 陈伟华
 */
@Data
@Schema(description = "字典项")
public class DictDTO {

    @Schema(description = "字典标签")
    private String label;

    @Schema(description = "字典值")
    private String value;

    @Schema(description = "字典编码")
    private String code;
}
