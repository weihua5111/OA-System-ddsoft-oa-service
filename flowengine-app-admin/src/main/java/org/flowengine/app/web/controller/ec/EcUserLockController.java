package org.flowengine.app.web.controller.ec;

import cn.dev33.satoken.annotation.SaCheckLogin;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.app.web.domain.bo.EcUserLockBo;
import org.flowengine.app.web.domain.vo.EcUserLockVo;
import org.flowengine.app.web.service.IEcUserLockService;
import org.flowengine.common.core.domain.R;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * 用户锁屏管理
 * <p>路径 /ec/user-lock。校验失败用 data.valid=false 表达而非 500，
 * 便于前端区分「接口失败」与「密码错误」。</p>
 */
@Slf4j
@Tag(name = "用户锁屏", description = "锁屏：状态查询、设密码、校验、开关锁")
@Validated
@RequiredArgsConstructor
@RestController
@RequestMapping("/ec/user-lock")
public class EcUserLockController {

    private final IEcUserLockService userLockService;

    @SaCheckLogin
    @GetMapping("/get")
    @Operation(summary = "查询锁屏状态", description = "仅返回 isLock/hasPassword，不含任何凭据")
    public R<EcUserLockVo> get() {
        return R.ok(userLockService.getStatus());
    }

    @SaCheckLogin
    @PutMapping("/set-password")
    @Operation(summary = "设置锁屏密码", description = "服务端 BCrypt 哈希后存储")
    public R<Void> setPassword(@RequestBody EcUserLockBo bo) {
        return userLockService.setPassword(bo.getPassword()) ? R.ok("success") : R.fail("设置失败");
    }

    @SaCheckLogin
    @PostMapping("/verify")
    @Operation(summary = "校验锁屏密码", description = "data.valid 表达结果，非异常")
    public R<Map<String, Boolean>> verify(@RequestBody EcUserLockBo bo) {
        return R.ok(Map.of("valid", userLockService.verify(bo.getPassword())));
    }

    @SaCheckLogin
    @PutMapping("/set-lock")
    @Operation(summary = "设置锁屏状态")
    public R<Void> setLock(@RequestBody EcUserLockBo bo) {
        return userLockService.setLock(Boolean.TRUE.equals(bo.getIsLock())) ? R.ok("success") : R.fail("设置失败");
    }
}
