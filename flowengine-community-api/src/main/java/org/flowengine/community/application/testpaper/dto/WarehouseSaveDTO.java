package org.flowengine.community.application.testpaper.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 试卷仓库保存 DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@Schema(description = "试卷仓库保存DTO")
public class WarehouseSaveDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "仓库ID（修改时传入）")
    private Long id;

    @NotBlank(message = "仓库名称不能为空")
    @Size(max = 50, message = "仓库名称长度不能超过50")
    @Schema(description = "仓库名称")
    private String name;

    @Size(max = 200, message = "仓库描述长度不能超过200")
    @Schema(description = "仓库描述")
    private String description;

    @Schema(description = "仓库类型")
    private String warehouseType;

    @Schema(description = "分类标签")
    private String categoryTags;
}
