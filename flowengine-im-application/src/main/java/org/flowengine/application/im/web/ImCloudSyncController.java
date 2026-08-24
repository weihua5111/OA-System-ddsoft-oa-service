package org.flowengine.application.im.web;

import cn.dev33.satoken.annotation.SaCheckLogin;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.application.im.service.ImCloudSyncService;
import org.flowengine.im.application.dto.CloudSyncRequestDTO;
import org.flowengine.im.application.dto.CloudSyncResponseDTO;
import org.flowengine.im.application.dto.UserPublicKeyDTO;
import org.flowengine.common.result.R;
import org.flowengine.infrastructure.im.config.ImSecurityUtil;
import org.flowengine.infrastructure.im.po.ImSyncRecordPO;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * IM云同步控制器
 * <p>
 * 高性能版云同步接口 (/fe/im/cloudSync/*)
 * 用于跨设备消息同步：
 * - /fe/im/cloudSync/sync           - 执行云同步
 * - /fe/im/cloudSync/publicKey    - 保存/获取公钥
 * - /fe/im/cloudSync/sessions     - 获取同步会话列表
 * - /fe/im/cloudSync/delete        - 删除同步记录
 *
 * @author ChenWeihua, FlowEngine
 */
@Slf4j
@Tag(name = "IM云同步接口", description = "云同步：跨设备消息同步、公钥管理")
@Validated
@RequiredArgsConstructor
@RestController
@RequestMapping("/fe/im/cloudSync")
public class ImCloudSyncController {

    private final ImCloudSyncService cloudSyncService;
    private final ImSecurityUtil securityUtil;

    /**
     * 执行云同步
     */
    @SaCheckLogin
    @PostMapping("/sync")
    @Operation(summary = "执行云同步", description = "同步设备间的消息记录，支持增量同步")
    public R<CloudSyncResponseDTO> sync(@RequestBody CloudSyncRequestDTO request) {
        try {
            Long userId = securityUtil.getCurrentUserId();
            if (userId == null) {
                return R.fail("用户未登录");
            }
            if (request.getUserId() == null) {
                request.setUserId(String.valueOf(userId));
            }
            return R.ok(cloudSyncService.sync(request));
        } catch (Exception e) {
            log.error("[CloudSync] 云同步失败: {}", e.getMessage());
            return R.fail("云同步失败: " + e.getMessage());
        }
    }

    /**
     * 保存用户公钥
     */
    @SaCheckLogin
    @PostMapping("/publicKey")
    @Operation(summary = "保存公钥", description = "保存端到端加密公钥")
    public R<UserPublicKeyDTO> savePublicKey(@RequestBody UserPublicKeyDTO dto) {
        try {
            Long userId = securityUtil.getCurrentUserId();
            if (userId == null) {
                return R.fail("用户未登录");
            }
            if (dto.getUserId() == null) {
                dto.setUserId(String.valueOf(userId));
            }
            return R.ok(cloudSyncService.savePublicKey(dto));
        } catch (Exception e) {
            log.error("[CloudSync] 保存公钥失败: {}", e.getMessage());
            return R.fail("保存公钥失败");
        }
    }

    /**
     * 获取用户公钥
     */
    @SaCheckLogin
    @GetMapping("/publicKey")
    @Operation(summary = "获取公钥", description = "获取指定用户的公钥")
    public R<UserPublicKeyDTO> getPublicKey(
            @Parameter(description = "用户ID") @RequestParam String userId) {
        try {
            UserPublicKeyDTO dto = cloudSyncService.getPublicKey(userId);
            if (dto == null) {
                return R.fail("公钥不存在");
            }
            return R.ok(dto);
        } catch (Exception e) {
            log.error("[CloudSync] 获取公钥失败: {}", e.getMessage());
            return R.fail("获取公钥失败");
        }
    }

    /**
     * 批量获取公钥
     */
    @SaCheckLogin
    @PostMapping("/publicKeys")
    @Operation(summary = "批量获取公钥", description = "批量获取多个用户的公钥")
    public R<List<UserPublicKeyDTO>> getPublicKeys(@RequestBody List<String> userIds) {
        try {
            return R.ok(cloudSyncService.getPublicKeys(userIds));
        } catch (Exception e) {
            log.error("[CloudSync] 批量获取公钥失败: {}", e.getMessage());
            return R.fail("批量获取公钥失败");
        }
    }

    /**
     * 获取同步会话列表
     */
    @SaCheckLogin
    @GetMapping("/sessions")
    @Operation(summary = "获取同步会话列表", description = "获取用户在所有设备上的同步会话记录")
    public R<List<ImSyncRecordPO>> getSyncSessions() {
        try {
            Long userId = securityUtil.getCurrentUserId();
            if (userId == null) {
                return R.fail("用户未登录");
            }
            return R.ok(cloudSyncService.getSyncSessions(String.valueOf(userId)));
        } catch (Exception e) {
            log.error("[CloudSync] 获取同步会话失败: {}", e.getMessage());
            return R.fail("获取同步会话失败");
        }
    }

    /**
     * 删除同步记录
     */
    @SaCheckLogin
    @DeleteMapping("/delete")
    @Operation(summary = "删除同步记录", description = "删除指定设备的同步记录")
    public R<Void> deleteSyncRecord(
            @Parameter(description = "设备ID") @RequestParam String deviceId) {
        try {
            Long userId = securityUtil.getCurrentUserId();
            if (userId == null) {
                return R.fail("用户未登录");
            }
            cloudSyncService.deleteSyncRecord(String.valueOf(userId), deviceId);
            return R.ok();
        } catch (Exception e) {
            log.error("[CloudSync] 删除同步记录失败: {}", e.getMessage());
            return R.fail("删除同步记录失败");
        }
    }
}
