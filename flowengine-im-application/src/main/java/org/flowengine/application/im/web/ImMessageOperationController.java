package org.flowengine.application.im.web;

import lombok.RequiredArgsConstructor;
import org.flowengine.application.im.dto.MessageAckDTO;
import org.flowengine.application.im.dto.MessageReadReceiptDTO;
import org.flowengine.application.im.dto.MessageWithdrawDTO;
import org.flowengine.application.im.service.ImMessageReadReceiptService;
import org.flowengine.application.im.service.ImMessageStateService;
import org.flowengine.application.im.service.ImMessageWithdrawService;
import org.flowengine.common.core.domain.R;
import org.springframework.web.bind.annotation.*;

import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;

/**
 * P0-1: 消息撤回和已读回执Controller
 * <p>
 * 提供消息撤回和已读回执的API接口
 *
 * @author FlowEngine
 * @date 2026-09-12
 */
@RestController
@RequestMapping("/im/message")
@RequiredArgsConstructor
public class ImMessageOperationController {

    private final ImMessageWithdrawService withdrawService;
    private final ImMessageReadReceiptService readReceiptService;
    private final ImMessageStateService messageStateService;

    /**
     * P0-1: 消息状态ACK
     */
    @PostMapping("/ack")
    public R<Void> messageAck(@Valid @RequestBody MessageAckDTO ackDTO) {
        boolean success = messageStateService.processAck(ackDTO);
        return success ? R.ok() : R.fail("ACK处理失败");
    }

    /**
     * 撤回消息
     */
    @PostMapping("/withdraw")
    public R<Void> withdraw(@RequestBody MessageWithdrawDTO withdrawDTO) {
        boolean success = withdrawService.withdrawMessage(withdrawDTO);
        return success ? R.ok() : R.fail("撤回失败");
    }

    /**
     * 检查消息是否可以撤回
     */
    @GetMapping("/withdraw/check")
    public R<Boolean> checkWithdraw(@RequestParam String msgId, @RequestParam Long userId) {
        boolean canWithdraw = withdrawService.canWithdraw(msgId, userId);
        return R.ok(canWithdraw);
    }

    /**
     * 检查消息是否已被撤回
     */
    @GetMapping("/withdraw/status")
    public R<Boolean> isWithdrawn(@RequestParam String msgId) {
        boolean isWithdrawn = withdrawService.isWithdrawn(msgId);
        return R.ok(isWithdrawn);
    }

    /**
     * 标记消息为已读
     */
    @PostMapping("/read")
    public R<Void> markAsRead(@RequestBody MessageReadReceiptDTO readReceiptDTO) {
        boolean success = readReceiptService.markAsRead(readReceiptDTO);
        return success ? R.ok() : R.fail("标记已读失败");
    }

    /**
     * 批量标记消息为已读
     */
    @PostMapping("/read/batch")
    public R<Integer> batchMarkAsRead(@RequestBody List<MessageReadReceiptDTO> readReceiptDTOList) {
        int successCount = readReceiptService.batchMarkAsRead(readReceiptDTOList);
        return R.ok(successCount);
    }

    /**
     * 获取消息的已读用户列表
     */
    @GetMapping("/read/users")
    public R<List<Long>> getReadUserIds(@RequestParam String msgId) {
        List<Long> readUserIds = readReceiptService.getReadUserIds(msgId);
        return R.ok(readUserIds);
    }

    /**
     * 获取消息的已读数量
     */
    @GetMapping("/read/count")
    public R<Integer> getReadCount(@RequestParam String msgId) {
        int readCount = readReceiptService.getReadCount(msgId);
        return R.ok(readCount);
    }

    /**
     * 检查用户是否已读消息
     */
    @GetMapping("/read/check")
    public R<Boolean> isReadByUser(@RequestParam String msgId, @RequestParam Long userId) {
        boolean isRead = readReceiptService.isReadByUser(msgId, userId);
        return R.ok(isRead);
    }

    /**
     * 获取会话的已读统计信息
     */
    @GetMapping("/read/statistics")
    public R<Map<String, Integer>> getSessionReadStatistics(@RequestParam String sessionId) {
        Map<String, Integer> statistics = readReceiptService.getSessionReadStatistics(sessionId);
        return R.ok(statistics);
    }
}
