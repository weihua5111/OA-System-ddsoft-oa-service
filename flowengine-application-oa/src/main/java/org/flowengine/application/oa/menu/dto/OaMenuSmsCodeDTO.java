package org.flowengine.application.oa.menu.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * 菜单验证码发送DTO
 *
 * @author ChenWeihua
 */
public record OaMenuSmsCodeDTO(
        @NotBlank(message = "手机号不能为空")
        String mobile
) {
}
