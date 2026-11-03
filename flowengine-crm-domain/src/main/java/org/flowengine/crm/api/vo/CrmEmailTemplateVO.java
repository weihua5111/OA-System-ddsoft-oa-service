package org.flowengine.crm.api.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 邮件模板（BP-07）。
 *
 * <p>20261102-chenweihua：原型《邮件模板》列表列是
 * 模板标题 / 模板分类 / 创建人员 / 创建时间 / 操作，
 * 新建面板另有富文本「模板正文」。
 */
@Data
@Schema(description = "邮件模板")
public class CrmEmailTemplateVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    @Schema(description = "模板标题")
    private String templateTitle;

    @Schema(description = "模板正文")
    private String templateContent;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long categoryId;

    @Schema(description = "模板分类名称")
    private String categoryName;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long createBy;

    @Schema(description = "创建人员姓名")
    private String createByName;

    @Schema(description = "创建时间")
    private LocalDateTime createTime;

    @Schema(description = "更新时间")
    private LocalDateTime updateTime;
}
