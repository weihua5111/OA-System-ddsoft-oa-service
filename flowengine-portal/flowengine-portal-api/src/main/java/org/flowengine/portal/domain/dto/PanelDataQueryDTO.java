package org.flowengine.portal.domain.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

import java.io.Serial;
import java.io.Serializable;

/**
 * 面板数据查询DTO
 *
 * @author 陈伟华
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class PanelDataQueryDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "布局ID")
    private String layoutId;

    @Schema(description = "布局类型：home-首页")
    private String layoutType;

    @Schema(description = "面板编码列表（逗号分隔）")
    private String panelCodes;

    @Schema(description = "用户ID")
    private Long userId;
}
