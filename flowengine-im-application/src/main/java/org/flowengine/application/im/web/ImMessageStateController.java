package org.flowengine.application.im.web;

import cn.dev33.satoken.annotation.SaCheckLogin;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.application.im.dto.MessageAckDTO;
import org.flowengine.application.im.service.ImMessageStateService;
import org.flowengine.common.result.R;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * IM消息状态控制器
 *
 * 统一处理 ACK / 去重 / 状态补偿入口。
 */
@Slf4j
@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/fe/im/message/state")
public class ImMessageStateController {

    private final ImMessageStateService messageStateService;

    @SaCheckLogin
    @PostMapping("/ack")
    public R<Void> ack(@RequestBody MessageAckDTO ack) {
        messageStateService.ack(ack.msgId(), ack.userId(), ack.status());
        return R.ok();
    }
}
