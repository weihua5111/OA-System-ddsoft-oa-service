package org.flowengine.application.oa.menu.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * 菜单验证DTO
 *
 * @author ChenWeihua
 */
public record OaMenuVerifyDTO(
        @NotBlank(message = "密码不能为空")
        String password
) {
}
