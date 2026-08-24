package org.flowengine.community.application.oa.form.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@Schema(description = "表单模板视图对象")
public class FormTemplateVO {
    @Schema(description = "模板ID")
    private String id;
    @Schema(description = "模板名称")
    private String name;
    @Schema(description = "模板编码")
    private String code;
    @Schema(description = "模板分类ID")
    private String categoryId;
    @Schema(description = "模板内容（JSON）")
    private String content;
    @Schema(description = "状态（0正常 1停用）")
    private String status;
    @Schema(description = "创建者")
    private String createBy;
    @Schema(description = "创建时间")
    private LocalDateTime createTime;
}
