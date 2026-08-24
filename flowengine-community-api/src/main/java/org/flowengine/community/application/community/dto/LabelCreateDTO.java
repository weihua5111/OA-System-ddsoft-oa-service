package org.flowengine.community.application.community.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
     * 标签创建 DTO
     *
     * @author 陈伟华
     * @since JDK 25
     */
@Data
@Schema(description = "标签创建DTO")
public class LabelCreateDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    public LabelCreateDTO() {}

    @Schema(description = "小组ID")
    private Long groupId;

    @NotBlank(message = "标签名称不能为空")
    @Size(max = 20, message = "标签名称长度不能超过20")
    @Schema(description = "标签名称")
    private String labelName;

    @Schema(description = "标签颜色")
    private String color;

    @Schema(description = "名称")
    private String name;

    @Schema(description = "获取标签名称")
    public String getLabelName() {
        return labelName != null ? labelName : name;
    }
}
