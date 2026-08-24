package org.flowengine.configuration.application.configuration.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 20260328-陈伟华-个人信息VO
 */
@Data
@Schema(description = "个人信息")
public class PersonalInfoVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "ID")
    private Long id;

    @Schema(description = "用户ID")
    private String userId;

    @Schema(description = "首页类型")
    private String homeType;

    @Schema(description = "首页类型值")
    private String homeTypeValue;

    @Schema(description = "桌面工具样式")
    private String desktopToolStyle;
}
