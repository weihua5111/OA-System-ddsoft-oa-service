package org.flowengine.application.business.domain.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 登录配置更新DTO
 *
 * @author 陈伟华
 */
@Data
@Schema(description = "登录配置更新DTO")
public class LoginConfigUpdateDTO {

    @Schema(description = "专题ID")
    @NotNull(message = "专题ID不能为空")
    private Long specialId;

    @Schema(description = "是否启用自定义登录页")
    private Integer customLoginEnabled;

    @Schema(description = "登录页标题")
    private String loginTitle;

    @Schema(description = "登录页Logo")
    private String loginLogo;

    @Schema(description = "登录页背景图")
    private String loginBackground;

    @Schema(description = "登录页描述")
    private String loginDescription;

    @Schema(description = "是否启用验证码")
    private Integer captchaEnabled;

    @Schema(description = "是否启用短信验证码")
    private Integer smsCaptchaEnabled;

    @Schema(description = "是否启用企业微信登录")
    private Integer wechatWorkEnabled;

    @Schema(description = "是否启用钉钉登录")
    private Integer dingtalkEnabled;

    @Schema(description = "是否启用LDAP登录")
    private Integer ldapEnabled;

    @Schema(description = "登录页自定义CSS")
    private String customCss;

    @Schema(description = "登录页自定义JS")
    private String customJs;
}
