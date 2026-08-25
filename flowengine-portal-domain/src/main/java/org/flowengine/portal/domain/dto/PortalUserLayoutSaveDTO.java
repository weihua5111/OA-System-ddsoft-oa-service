package org.flowengine.portal.domain.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

import java.io.Serial;
import java.io.Serializable;

/**
 * 用户布局保存DTO
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class PortalUserLayoutSaveDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private String id;
    private Long userId;
    @NotBlank(message = "布局名称不能为空")
    private String layoutName;
    private String layoutType;
    @NotBlank(message = "布局配置不能为空")
    private String layoutConfig;
    private String isDefault;
    private String status;
    private Integer sortNo;
    private String remark;
}
