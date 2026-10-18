package org.flowengine.web.controller;

import cn.dev33.satoken.annotation.SaIgnore;
import cn.hutool.captcha.generator.CodeGenerator;
import cn.hutool.captcha.generator.MathGenerator;
import cn.hutool.captcha.generator.RandomGenerator;
import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.RandomUtil;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.constraints.NotBlank;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.constant.Constants;
import org.flowengine.common.core.constant.GlobalConstants;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.SpringUtils;
import org.flowengine.common.mail.config.properties.MailProperties;
import org.flowengine.common.mail.utils.MailUtils;
import org.flowengine.common.ratelimiter.annotation.RateLimiter;
import org.flowengine.common.ratelimiter.enums.LimitType;
import org.flowengine.common.redis.utils.RedisUtils;
import org.flowengine.common.web.config.properties.CaptchaProperties;
import org.flowengine.common.web.core.WaveAndCircleCaptcha;
import org.flowengine.web.domain.vo.CaptchaVo;
import org.springframework.expression.Expression;
import org.springframework.expression.ExpressionParser;
import org.springframework.expression.spel.standard.SpelExpressionParser;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.awt.*;
import java.time.Duration;

/**
 * Captcha controller
 *
 * <p>20261018-chenweihua-安全整改（L-6）：类级 {@code @SaIgnore} 已删除，逐方法标注。
 * 验证码必须在登录前获取，4 个端点业务上都必须匿名；写在类上会让将来新增的
 * 端点默认匿名且无提示，改成方法级后新增端点需要显式声明。</p>
 *
 * @author 陈伟华
 */
@Slf4j
@Validated
@RequiredArgsConstructor
@RestController
public class CaptchaController {

    private final CaptchaProperties captchaProperties;
    private final MailProperties mailProperties;

    /**
     * SMS captcha (not supported yet)
     *
     * @param phonenumber User phone number
     */
    @Operation(summary = "SMS captcha", description = "Not supported, please use email captcha")
    @SaIgnore
    @GetMapping("/resource/sms/code")
    public R<Void> smsCode(@NotBlank(message = "{user.phonenumber.not.blank}") String phonenumber) {
        String maskedPhone = cn.hutool.core.util.DesensitizedUtil.mobilePhone(phonenumber);
        log.warn("[smsCode] SMS captcha not supported, phone={}", maskedPhone);
        return R.fail("SMS captcha not supported, please use email captcha");
    }

    /**
     * Email captcha
     *
     * @param email Email address
     */
    @SaIgnore
    @GetMapping("/resource/email/code")
    public R<Void> emailCode(@NotBlank(message = "{user.email.not.blank}") String email) {
        if (!mailProperties.getEnabled()) {
            return R.fail("Email service is not enabled");
        }
        // 20260506-陈伟华-直接调用实现方法，避免 AOP 代理问题
        emailCodeImpl(email);
        return R.ok();
    }

    /**
     * Email captcha implementation
     * Separated method to avoid rate limiter running after captcha is disabled
     */
    @RateLimiter(key = "#email", time = 60, count = 5)
    public void emailCodeImpl(String email) {
        String key = GlobalConstants.CAPTCHA_CODE_KEY + email;
        String code = RandomUtil.randomNumbers(4);
        RedisUtils.setCacheObject(key, code, Duration.ofMinutes(Constants.CAPTCHA_EXPIRATION));
        try {
            MailUtils.sendText(email, "Login Captcha", "Your captcha code is: " + code + ", valid for " + Constants.CAPTCHA_EXPIRATION + " minutes. Please fill in as soon as possible.");
        } catch (Exception e) {
            log.error("Email captcha send failed => {}", e.getMessage());
            throw new ServiceException(e.getMessage());
        }
    }

    /**
     * Design captcha (compatible with srjeeping old path)
     * Original path: GET /api/oauth/captcha/image
     * Frontend oauth/index.ts imageCaptcha() calls this
     * Note: Actual captcha is provided by /auth/code, this redirects to /auth/code
     */
    @Operation(summary = "Design captcha image", description = "Compatible with srjeeping, maps to /auth/code")
    @SaIgnore
    @GetMapping("/api/oauth/captcha/image")
    public R<CaptchaVo> imageCaptcha() {
        return getCode();
    }

    /**
     * Generate captcha
     */
    @SaIgnore
    @GetMapping("/auth/code")
    public R<CaptchaVo> getCode() {
        boolean captchaEnabled = captchaProperties.isEnable();
        if (!captchaEnabled) {
            CaptchaVo captchaVo = new CaptchaVo();
            captchaVo.setCaptchaEnabled(false);
            return R.ok(captchaVo);
        }
        return R.ok(SpringUtils.getAopProxy(this).getCodeImpl());
    }

    /**
     * Generate captcha implementation
     * Separated method to avoid rate limiter running after captcha is disabled
     */
    @RateLimiter(time = 60, count = 30, limitType = LimitType.IP)
    public CaptchaVo getCodeImpl() {
        String uuid = IdUtil.simpleUUID();
        String verifyKey = GlobalConstants.CAPTCHA_CODE_KEY + uuid;
        String captchaType = captchaProperties.getType();
        CodeGenerator codeGenerator;
        if ("math".equals(captchaType)) {
            codeGenerator = new MathGenerator(captchaProperties.getNumberLength(), false);
        } else {
            codeGenerator = new RandomGenerator(captchaProperties.getCharLength());
        }
        WaveAndCircleCaptcha captcha = new WaveAndCircleCaptcha(160, 60);
        captcha.setFont(new Font("Arial", Font.BOLD, 45));
        captcha.setGenerator(codeGenerator);
        captcha.createCode();
        String code = captcha.getCode();
        if ("math".equals(captchaType)) {
            ExpressionParser parser = new SpelExpressionParser();
            String expStr = code.replace("=", "").replace(" ", "");
            Expression exp = parser.parseExpression(expStr);
            code = exp.getValue(String.class);
        }
        RedisUtils.setCacheObject(verifyKey, code, Duration.ofMinutes(Constants.CAPTCHA_EXPIRATION));
        CaptchaVo captchaVo = new CaptchaVo();
        captchaVo.setUuid(uuid);
        captchaVo.setImg(captcha.getImageBase64());
        captchaVo.setExpireIn(Constants.CAPTCHA_EXPIRATION * 60);
        return captchaVo;
    }

}
