package org.flowengine.application.im.web;

import cn.dev33.satoken.annotation.SaCheckLogin;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.im.domain.repository.ImSecurityPort;
import org.flowengine.im.domain.repository.ImUserStatusPort;
import org.flowengine.infrastructure.im.config.ImUserStatusService;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * IM 在线状态 API
 * <p>
 * POST /fe/im/status/update
 * GET  /fe/im/status/user/{userId}
 */
@Slf4j
@RestController
@RequestMapping("/fe/im/status")
@RequiredArgsConstructor
public class ImStatusController {

    private final ImUserStatusPort userStatusService;
    private final ImSecurityPort securityUtil;

    @SaCheckLogin
    @PostMapping("/update")
    public R<Map<String, Object>> updateStatus(@RequestParam String status) {
        String currentUserId = securityUtil.getCurrentUserIdString();
        if (currentUserId == null || currentUserId.isBlank()) {
            return R.ok(Map.of("success", false, "error", "未登录"));
        }
        userStatusService.updateStatus(currentUserId, status);
        return R.ok(Map.of(
                "success", true,
                "userId", currentUserId,
                "status", ImUserStatusService.normalize(status),
                "timestamp", System.currentTimeMillis()
        ));
    }

    @SaCheckLogin
    @GetMapping("/user/{userId}")
    public R<Map<String, Object>> getUserStatus(@PathVariable String userId) {
        String currentUserId = securityUtil.getCurrentUserIdString();
        if (currentUserId == null || currentUserId.isBlank()) {
            return R.ok(Map.of("error", "未登录"));
        }
        Map<String, Object> data = userStatusService.getUserStatus(userId);
        data.put("success", true);
        return R.ok(data);
    }
}
