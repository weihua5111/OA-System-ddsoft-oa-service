package org.flowengine.admin.application.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 应用分类分页查询DTO
 *
 * @author 陈伟华
 */
@Data
@Schema(description = "应用分类分页查询DTO")
public class AppClassifyPageDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "页码")
    @NotNull(message = "页码不能为空")
    private Integer pageNum = 1;

    @Schema(description = "每页数量")
    @NotNull(message = "每页数量不能为空")
    private Integer pageSize = 10;

    @Schema(description = "页码(兼容前端pageNo)")
    private Integer pageNo;

    @Schema(description = "每页数量(兼容前端pageSize)")
    private Integer pageSizeParam;

    @Schema(description = "分类名称")
    private String classifyName;

    @Schema(description = "分类编码")
    private String classifyCode;

    @Schema(description = "类型")
    private String type;

    @Schema(description = "父级ID")
    private Long parentId;

    @Schema(description = "状态")
    private Integer status;
}
