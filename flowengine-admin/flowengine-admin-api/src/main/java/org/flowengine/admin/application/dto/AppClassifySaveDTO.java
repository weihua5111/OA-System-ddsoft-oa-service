package org.flowengine.admin.application.dto;

import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.deser.std.NumberDeserializers;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 应用分类保存DTO
 *
 * @author 陈伟华
 */
@Data
@Schema(description = "应用分类保存DTO")
public class AppClassifySaveDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "ID（更新时需要）")
    @JsonSerialize(using = ToStringSerializer.class)
    @JsonDeserialize(using = NumberDeserializers.LongDeserializer.class)
    private Long id;

    @Schema(description = "分类名称")
    @NotBlank(message = "分类名称不能为空")
    private String classifyName;

    @Schema(description = "分类编码（可不填，系统将自动生成）")
    private String classifyCode;

    @Schema(description = "分类类型")
    private String type;

    @Schema(description = "业务类型")
    private String businessType;

    @Schema(description = "父级ID")
    private Long parentId;

    @Schema(description = "排序")
    private Integer sort = 0;

    @Schema(description = "图标")
    private String icon;

    @Schema(description = "背景色")
    private String backgroundColor;

    @Schema(description = "状态：0-禁用，1-启用")
    private Integer status = 1;

    @Schema(description = "是否显示：0-隐藏，1-显示")
    private Integer showFlag = 1;

    @Schema(description = "备注")
    private String remark;
}
