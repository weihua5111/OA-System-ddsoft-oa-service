package org.flowengine.web.controller;

import cn.dev33.satoken.annotation.SaIgnore;
import cn.hutool.captcha.generator.CodeGenerator;
import cn.hutool.core.util.IdUtil;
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
import org.flowengine.common.sms.core.SmsCaptchaSender;
import org.flowengine.common.web.config.properties.CaptchaProperties;
import org.flowengine.common.web.core.SecureCaptchaGenerator;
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
     * 20261020-chenweihua-短信验证码发送器
     */
    private final SmsCaptchaSender smsCaptchaSender;

    /**
     * SMS captcha
     *
     * <p>20261020-chenweihua-补齐实现。此前本端点直接返回
     * {@code R.fail("SMS captcha not supported, please use email captcha")}，
     * 而客户端的短信登录（{@code POST /auth/login} 的 {@code grantType=sms}）
     * 与 {@code SmsAuthStrategy.validateSmsCode} 都已就绪、只差发码这一步，
     * 结果整条短信登录链路是死的：客户端拿到验证码永远收不到。</p>
     *
     * <p>工程本来就引入了 SMS4J 且 server 模块已依赖 {@code flowengine-common-sms}，
     * 这里补上发送通道即可。</p>
     *
     * <p>注意：真正的发送还需要部署侧配置好 {@code sms4j.configs.<configId>} 的
     * accessKey / 短信签名 / 模板，并把 {@code captcha.sms.enabled} 打开；
     * 未配置时本端点会明确返回「短信服务未启用/未配置」，而不是假装不支持。</p>
     *
     * @param phonenumber User phone number
     */
    @Operation(summary = "SMS captcha", description = "发送短信验证码")
    @SaIgnore
    @GetMapping("/resource/sms/code")
    public R<Void> smsCode(@NotBlank(message = "{user.phonenumber.not.blank}") String phonenumber) {
        if (!smsCaptchaSender.isEnabled()) {
            return R.fail("短信验证码服务未启用");
        }
        // 与 emailCodeImpl 同理：自调用会跳过 Spring AOP，@RateLimiter 根本不生效，
        // 必须通过代理调用（见 emailCodeImpl 的注释）
        SpringUtils.getAopProxy(this).smsCodeImpl(phonenumber);
        return R.ok();
    }

    /**
     * SMS captcha implementation
     * <p>与 {@link #emailCodeImpl(String)} 同款结构：拆出实现方法，让限流注解能被代理拦截。</p>
     */
    @RateLimiter(key = "#phonenumber", time = 60, count = 5)
    public void smsCodeImpl(String phonenumber) {
        // 验证码 key 必须与 SmsAuthStrategy.validateSmsCode 的取值完全一致，
        // 否则发出去的码登录时校验不到
        String key = GlobalConstants.CAPTCHA_CODE_KEY + phonenumber;
        String code = SecureCaptchaGenerator.randomNumbers(
                Math.max(1, smsCaptchaSender.getCodeLength()));
        RedisUtils.setCacheObject(key, code, Duration.ofMinutes(Constants.CAPTCHA_EXPIRATION));
        try {
            smsCaptchaSender.sendCaptcha(phonenumber, code);
        } catch (Exception e) {
            log.error("[smsCode] 短信验证码发送失败 => {}", e.getMessage());
            // 发送失败必须把刚写入的验证码作废：留着的码用户在 TTL 内理论上可被拿去登录，
            // 但用户根本没收到短信，只会造成「提示了验证码却登不进去」的假象
            RedisUtils.deleteObject(key);
            throw new ServiceException(e.getMessage());
        }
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
        // 20260506-陈伟华：原为 emailCodeImpl(email) 直接自调用。
        // 20261019-限流链路核查订正：原注释「直接调用实现方法，避免 AOP 代理问题」把因果说反了——
        // 自调用恰恰会让 Spring AOP **完全跳过** @RateLimiter（代理不介入），
        // 于是 emailCodeImpl 上的 `@RateLimiter(key="#email", time=60, count=5)` 永远不生效。
        // 本类 46 行后的 getCode() 用 SpringUtils.getAopProxy(this).getCodeImpl() 才是正确写法
        // （那里同样把实现方法拆出来，就是为了让限流注解能被代理拦截），这里对齐。
        // 注意：本条注解当前仍不生效——切面 Bean 由 flowengine.ratelimiter.enabled 门控而该开关全仓无赋值，
        // 详见 §12-D；本行只消除「开关打开后仍然不生效」这第二个独立缺陷。
        SpringUtils.getAopProxy(this).emailCodeImpl(email);
        return R.ok();
    }

    /**
     * Email captcha implementation
     * Separated method to avoid rate limiter running after captcha is disabled
     */
    @RateLimiter(key = "#email", time = 60, count = 5)
    public void emailCodeImpl(String email) {
        String key = GlobalConstants.CAPTCHA_CODE_KEY + email;
        // 20261019-安全整改：验证码属于凭据，随机源必须是 SecureRandom。
        // 原用 Hutool RandomUtil.randomNumbers(4)，而 RandomUtil.getRandom() 内部是
        // ThreadLocalRandom（非密码学），与项目在 OaMenuAppService 里定下的 L-7 口径不一致。
        String code = SecureCaptchaGenerator.randomNumbers(4);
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
        // 20261019-安全整改：改用 SecureRandom 随机源，输出形状与原 Hutool
        // MathGenerator/RandomGenerator 完全一致（字符集 62 个、算式形如 "8-1="），
        // 下方 SpEL 求值与前端比对逻辑均无需改动。详见 SecureCaptchaGenerator。
        if ("math".equals(captchaType)) {
            codeGenerator = SecureCaptchaGenerator.mathGenerator(captchaProperties.getNumberLength());
        } else {
            codeGenerator = SecureCaptchaGenerator.charGenerator(captchaProperties.getCharLength());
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
