package org.flowengine.application.im.web;

import cn.dev33.satoken.annotation.SaCheckLogin;
import lombok.RequiredArgsConstructor;
import org.flowengine.application.im.dto.MessageAckDTO;
import org.flowengine.application.im.dto.MessageReadReceiptDTO;
import org.flowengine.application.im.dto.MessageWithdrawDTO;
import org.flowengine.application.im.service.ImMessageReadReceiptService;
import org.flowengine.application.im.service.ImMessageStateService;
import org.flowengine.application.im.service.ImMessageWithdrawService;
import org.flowengine.common.result.R;
import org.flowengine.infrastructure.im.config.ImSecurityUtil;
import org.springframework.web.bind.annotation.*;

import jakarta.validation.Valid;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.springframework.validation.annotation.Validated;

/**
 * 消息撤回 / 已读 / ACK（legacy 路径 {@code /im/message}）。
 * 20260912：强制登录；ACK/已读/撤回均以当前登录用户为准，禁止 body 伪造 userId。
 */
@RestController
@RequestMapping("/im/message")
@RequiredArgsConstructor
@SaCheckLogin
public class ImMessageOperationController {

    private final ImMessageWithdrawService withdrawService;
    private final ImMessageReadReceiptService readReceiptService;
    private final ImMessageStateService messageStateService;
    private final ImSecurityUtil securityUtil;

    @PostMapping("/ack")
    public R<Void> messageAck(@Valid @RequestBody MessageAckDTO ackDTO) {
        String uid = requireLoginUserId();
        MessageAckDTO safe = new MessageAckDTO(
                ackDTO.msgId(),
                uid,
                ackDTO.status(),
                ackDTO.timestamp(),
                ackDTO.traceId()
        );
        boolean success = messageStateService.processAck(safe);
        return success ? R.ok() : R.fail("ACK处理失败");
    }

    @PostMapping("/withdraw")
    public R<Void> withdraw(@Validated @RequestBody MessageWithdrawDTO withdrawDTO) {
        String uid = requireLoginUserId();
        long userId;
        try {
            userId = Long.parseLong(uid);
        } catch (NumberFormatException e) {
            return R.fail("用户身份无效");
        }
        MessageWithdrawDTO safe = new MessageWithdrawDTO(
                withdrawDTO.msgId(),
                userId,
                withdrawDTO.reason(),
                withdrawDTO.sessionId()
        );
        boolean success = withdrawService.withdrawMessage(safe);
        return success ? R.ok() : R.fail("撤回失败");
    }

    @GetMapping("/withdraw/check")
    public R<Boolean> checkWithdraw(@RequestParam String msgId) {
        String uid = requireLoginUserId();
        boolean canWithdraw = withdrawService.canWithdraw(msgId, Long.parseLong(uid));
        return R.ok(canWithdraw);
    }

    @GetMapping("/withdraw/status")
    public R<Boolean> isWithdrawn(@RequestParam String msgId) {
        requireLoginUserId();
        boolean isWithdrawn = withdrawService.isWithdrawn(msgId);
        return R.ok(isWithdrawn);
    }

    @PostMapping("/read")
    public R<Void> markAsRead(@Validated @RequestBody MessageReadReceiptDTO readReceiptDTO) {
        String uid = requireLoginUserId();
        long userId;
        try {
            userId = Long.parseLong(uid);
        } catch (NumberFormatException e) {
            return R.fail("用户身份无效");
        }
        MessageReadReceiptDTO safe = new MessageReadReceiptDTO(
                readReceiptDTO.msgId(),
                userId,
                readReceiptDTO.sessionId(),
                readReceiptDTO.deviceId()
        );
        boolean success = readReceiptService.markAsRead(safe);
        return success ? R.ok() : R.fail("标记已读失败");
    }

    @PostMapping("/read/batch")
    public R<Integer> batchMarkAsRead(@Validated @RequestBody List<@Valid MessageReadReceiptDTO> readReceiptDTOList) {
        String uid = requireLoginUserId();
        long userId = Long.parseLong(uid);
        List<MessageReadReceiptDTO> safeList = new ArrayList<>();
        if (readReceiptDTOList != null) {
            for (MessageReadReceiptDTO dto : readReceiptDTOList) {
                if (dto == null) continue;
                safeList.add(new MessageReadReceiptDTO(dto.msgId(), userId, dto.sessionId(), dto.deviceId()));
            }
        }
        int successCount = readReceiptService.batchMarkAsRead(safeList);
        return R.ok(successCount);
    }

    @GetMapping("/read/users")
    public R<List<Long>> getReadUserIds(@RequestParam String msgId) {
        requireLoginUserId();
        List<Long> readUserIds = readReceiptService.getReadUserIds(msgId);
        return R.ok(readUserIds);
    }

    @GetMapping("/read/count")
    public R<Integer> getReadCount(@RequestParam String msgId) {
        requireLoginUserId();
        int readCount = readReceiptService.getReadCount(msgId);
        return R.ok(readCount);
    }

    @GetMapping("/read/check")
    public R<Boolean> isReadByUser(@RequestParam String msgId) {
        String uid = requireLoginUserId();
        boolean isRead = readReceiptService.isReadByUser(msgId, Long.parseLong(uid));
        return R.ok(isRead);
    }

    @GetMapping("/read/statistics")
    public R<Map<String, Integer>> getSessionReadStatistics(@RequestParam String sessionId) {
        requireLoginUserId();
        Map<String, Integer> statistics = readReceiptService.getSessionReadStatistics(sessionId);
        return R.ok(statistics);
    }

    private String requireLoginUserId() {
        String uid = securityUtil.getCurrentUserIdString();
        if (uid == null || uid.isBlank()) {
            throw new IllegalStateException("未登录");
        }
        return uid;
    }
}
