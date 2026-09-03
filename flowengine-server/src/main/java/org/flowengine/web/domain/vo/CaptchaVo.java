package org.flowengine.web.domain.vo;

import lombok.Data;

/**
 * 验证码信息
 *
 * @author Michelle.Chung
 */
@Data
public class CaptchaVo {

    /**
     * 是否开启验证码
     */
    private Boolean captchaEnabled = true;

    private String uuid;

    /**
     * 验证码图片
     */
    private String img;

    /**
     * 验证码有效期（秒）
     * 20260511-陈伟华-新增：前端倒计时显示
     */
    private Integer expireIn = 300;

}
