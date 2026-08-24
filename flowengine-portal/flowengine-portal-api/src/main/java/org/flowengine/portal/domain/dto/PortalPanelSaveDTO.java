package org.flowengine.portal.domain.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

import java.io.Serial;
import java.io.Serializable;

/**
 * 面板保存DTO
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class PortalPanelSaveDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private String id;
    @NotBlank(message = "面板编码不能为空")
    private String panelCode;
    @NotBlank(message = "面板名称不能为空")
    private String panelName;
    private String panelType;
    private String category;
    private String icon;
    private String description;
    private String configJson;
    private String dataApi;
    private String componentPath;
    private Integer sortNo;
    private String status;
    private String userConfigurable;
    private Integer defaultSpan;
    private Integer defaultHeight;
}
