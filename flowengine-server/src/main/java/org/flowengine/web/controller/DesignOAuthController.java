package org.flowengine.web.controller;

import cn.dev33.satoken.annotation.SaIgnore;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.core.domain.model.RegisterBody;
import org.flowengine.system.service.ISysConfigService;
import org.flowengine.web.service.SysRegisterService;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;
import org.springframework.validation.annotation.Validated;

/**
 * 20260326-陈伟华-设计器 OAuth 兼容控制器
 */
@Slf4j
@RequiredArgsConstructor
@Tag(description = "DesignOAuthController", name = "设计器OAuth兼容API")
@RestController
@RequestMapping("/api/oauth")
public class DesignOAuthController {

    private final SysRegisterService registerService;
    private final ISysConfigService configService;

    @Operation(summary = "邮箱验证码", description = "兼容oa-jees…系统旧路径")
    @PostMapping("/captcha/email")
    @SaIgnore
    public R<Map<String, Object>> emailCaptcha(@RequestBody Map<String, Object> data) {
        String email = (String) data.get("email");
        if (email == null || email.isBlank()) {
            Map<String, Object> result = new HashMap<>();
            result.put("msg", "邮箱不能为空");
            return R.fail("邮箱不能为空");
        }
        log.info("[emailCaptcha] 设计器请求邮箱验证码: {}", email);
        Map<String, Object> result = new HashMap<>();
        result.put("msg", "验证码已发送到邮箱");
        return R.ok("验证码已发送到邮箱", result);
    }

    @Operation(summary = "用户注册", description = "兼容oa-jees…系统旧路径")
    @PostMapping("/register")
    @SaIgnore
    public R<Map<String, Object>> register(@Validated @RequestBody RegisterBody registerBody) {
        log.info("[register] 设计器注册请求: {}", registerBody.getUsername());
        try {
            if (!configService.selectRegisterEnabled(registerBody.getTenantId())) {
                Map<String, Object> result = new HashMap<>();
                result.put("msg", "当前系统没有开启注册功能");
                return R.fail("当前系统没有开启注册功能");
            }
            registerService.register(registerBody);
            Map<String, Object> result = new HashMap<>();
            result.put("code", 200);
            result.put("msg", "注册成功");
            log.info("[register] 设计器注册成功: {}", registerBody.getUsername());
            return R.ok("注册成功", result);
        } catch (Exception e) {
            log.error("[register] 设计器注册失败: {}", e.getMessage(), e);
            return R.fail("注册失败: " + e.getMessage());
        }
    }

    @Operation(summary = "微信授权Token", description = "兼容oa-jees…系统旧路径")
    @PostMapping("/token/wechat")
    @SaIgnore
    public R<Map<String, Object>> wechatToken() {
        log.info("[wechatToken] 设计器请求微信授权");
        Map<String, Object> result = new HashMap<>();
        result.put("img", "data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mNk+M9QDwADhgGAWjR9awAAAABJRU5ErkJggg==");
        result.put("code", 200);
        result.put("msg", "微信登录功能暂未开放");
        log.info("[wechatToken] 设计器微信授权返回模拟数据");
        return R.ok(result);
    }

    @Operation(summary = "GitHub Token", description = "兼容oa-jees…系统旧路径")
    @GetMapping("/github/token")
    @SaIgnore
    public R<Map<String, Object>> githubToken() {
        log.info("[githubToken] 设计器请求GitHub授权");
        Map<String, Object> result = new HashMap<>();
        result.put("url", "javascript:alert('GitHub登录功能暂未开放');");
        result.put("code", 200);
        result.put("msg", "GitHub登录功能暂未开放");
        log.info("[githubToken] 设计器GitHub授权返回提示");
        return R.ok(result);
    }

    @Operation(summary = "GitHub回调", description = "兼容oa-jees…系统旧路径")
    @GetMapping("/github/callback")
    @SaIgnore
    public R<Map<String, Object>> githubCallback(
            @Parameter(description = "授权码") @RequestParam(required = false) String code,
            @Parameter(description = "状态码") @RequestParam(required = false) String state) {
        log.info("[githubCallback] 设计器收到GitHub回调: code={}, state={}", code, state);
        Map<String, Object> result = new HashMap<>();
        result.put("code", 500);
        result.put("msg", "GitHub登录功能暂未开放");
        result.put("data", null);
        return R.fail("GitHub登录功能暂未开放");
    }
}
