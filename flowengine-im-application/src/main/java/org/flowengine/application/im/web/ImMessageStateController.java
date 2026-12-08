package org.flowengine.application.im.web;

import cn.dev33.satoken.annotation.SaCheckLogin;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.application.im.dto.MessageAckDTO;
import org.flowengine.application.im.service.ImMessageStateService;
import org.flowengine.common.core.domain.R;
import org.flowengine.infrastructure.im.config.ImSecurityUtil;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * IM消息状态控制器
 * <p>
 * ACK 强制使用登录用户，禁止 body 伪造 userId。
 */
@Slf4j
@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/fe/im/message/state")
public class ImMessageStateController {

    private final ImMessageStateService messageStateService;
    private final ImSecurityUtil securityUtil;

    @SaCheckLogin
    @PostMapping("/ack")
    public R<Void> ack(@RequestBody MessageAckDTO ack) {
        String uid = securityUtil.getCurrentUserIdString();
        if (uid == null || uid.isBlank()) {
            return R.fail("未登录");
        }
        messageStateService.ack(ack.msgId(), uid, ack.status());
        return R.ok("success");
    }
}
