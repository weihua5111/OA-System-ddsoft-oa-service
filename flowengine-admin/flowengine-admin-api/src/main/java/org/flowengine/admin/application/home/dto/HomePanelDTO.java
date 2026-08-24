package org.flowengine.admin.application.home.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * 首页面板DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@Schema(description = "首页面板DTO")
public class HomePanelDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "面板ID")
    private Long id;

    @Schema(description = "面板代码")
    private String panelCode;

    @Schema(description = "模板名称")
    private String panelName;

    @Schema(description = "面板配置(JSON)")
    private List<PanelItemDTO> panelConfig;

    @Schema(description = "是否默认 0-否 1-是")
    private String isDefault;

    @Schema(description = "创建用户ID")
    private String userId;

    @Schema(description = "用户名")
    private String userName;

    @Schema(description = "备注")
    private String remark;

    @Schema(description = "创建时间")
    private String createTime;
}
