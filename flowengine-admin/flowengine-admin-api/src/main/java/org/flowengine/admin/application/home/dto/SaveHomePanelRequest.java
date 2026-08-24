package org.flowengine.admin.application.home.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 保存首页面板请求DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@Schema(description = "保存首页面板请求DTO")
public class SaveHomePanelRequest implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "面板ID(新增时为空)")
    private Long id;

    @NotBlank(message = "面板代码不能为空")
    @Schema(description = "面板代码", required = true)
    private String panelCode;

    @NotBlank(message = "模板名称不能为空")
    @Schema(description = "模板名称", required = true)
    private String panelName;

    @Schema(description = "面板配置(JSON)")
    private String panelConfig;

    @Schema(description = "是否默认 0-否 1-是")
    private String isDefault;

    @Schema(description = "备注")
    private String remark;
}
