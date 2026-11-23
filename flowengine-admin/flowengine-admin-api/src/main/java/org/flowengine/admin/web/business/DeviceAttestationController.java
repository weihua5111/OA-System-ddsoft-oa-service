package org.flowengine.admin.web.business;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaIgnore;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.business.service.DeviceAttestService;
import org.flowengine.admin.domain.model.business.entity.DeviceCredential;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 官方客户端准入端点（20261121-chenweihua）。
 *
 * <p>challenge 必须匿名可达：桌面端在登录前/登录后都要取质询值，且该端点本身
 * 被列入 DeviceAttestProperties.excludedPathPatterns，不会形成「取挑战也要签名」的死锁。
 */
@Slf4j
@Validated
@RestController("feDeviceAttestController")
@RequestMapping("/fe/business/device-attest")
@RequiredArgsConstructor
public class DeviceAttestationController {

    private final DeviceAttestService deviceAttestService;

    /** 签发一次性质询值；前端用它对 method/path/bodyHash/ts/challenge 做 RSA-PSS 签名 */
    @SaIgnore
    @GetMapping("/challenge")
    public R<DeviceAttestService.Challenge> challenge() {
        return R.ok(deviceAttestService.issueChallenge());
    }

    /** 注册设备公钥，初始状态 PENDING，须管理员审批后才可参与验签 */
    @PostMapping("/enroll")
    public R<DeviceAttestService.EnrollResult> enroll(@RequestBody DeviceAttestService.EnrollRequest request) {
        try {
            return R.ok(deviceAttestService.enroll(request, LoginHelper.getUserId(), LoginHelper.getTenantId()));
        } catch (IllegalArgumentException e) {
            return R.fail(400, e.getMessage());
        }
    }

    /** 管理员查看已注册设备凭据 */
    @SaCheckPermission("system:device:list")
    @GetMapping("/list")
    public R<List<DeviceCredential>> list() {
        return R.ok(deviceAttestService.listCredentials());
    }

    /** 审批：PENDING → ACTIVE */
    @SaCheckPermission("system:device:edit")
    @PutMapping("/admin/approve/{keyId}")
    public R<Void> approve(@PathVariable String keyId) {
        return deviceAttestService.approve(keyId) ? R.ok() : R.fail("凭据不存在或已处理");
    }

    /** 吊销：任意状态 → REVOKED；换机/丢失时先吊销旧凭据再重新 enroll */
    @SaCheckPermission("system:device:edit")
    @PutMapping("/admin/revoke/{keyId}")
    public R<Void> revoke(@PathVariable String keyId) {
        return deviceAttestService.revoke(keyId) ? R.ok() : R.fail("凭据不存在");
    }
}
