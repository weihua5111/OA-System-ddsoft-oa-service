package org.flowengine.workflow.application.form.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 表单版本DTO
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
@Schema(description = "表单版本")
public class FormVersionDTO implements Serializable {

    @Schema(description = "版本ID")
    private Long id;

    @Schema(description = "版本号")
    private Integer version;

    @Schema(description = "表单JSON配置")
    private String json;

    @Schema(description = "备注")
    private String remark;

    @Schema(description = "创建时间")
    private LocalDateTime createTime;

    @Schema(description = "是否为当前版本")
    private Boolean isCurrent;
}
