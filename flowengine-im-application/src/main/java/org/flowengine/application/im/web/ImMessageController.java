package org.flowengine.application.im.web;

import cn.dev33.satoken.annotation.SaCheckLogin;
import com.alibaba.fastjson.JSONObject;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.application.im.dto.MessageDTO;
import org.flowengine.application.im.dto.SendMessageCommand;
import org.flowengine.application.im.service.ImMessageApplicationService;
import org.flowengine.application.im.service.ImSessionApplicationService;
import org.flowengine.common.result.R;
import org.flowengine.infrastructure.im.config.ImSecurityUtil;
import org.springframework.http.MediaType;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 20260426-陈伟华-IM消息Controller
 * <p>
 * 高性能版消息接口 (/fe/im/message/*)
 * 对齐前端 V2 API：
 * - /fe/im/message/send        - 发送消息
 * - /fe/im/message/history    - 获取历史消息
 * - /fe/im/message/read       - 标记已读
 * - /fe/im/message/withdraw  - 撤回消息
 * - /fe/im/message/unread     - 获取未读数
 * - /fe/im/message/readInfo   - 获取已读人员
 *
 * @author ChenWeihua, FlowEngine
 */
@Slf4j
@Tag(name = "IM消息接口", description = "消息发送、历史查询、已读撤回")
@Validated
@RequiredArgsConstructor
@RestController
@RequestMapping("/fe/im/message")
public class ImMessageController {

    private final ImMessageApplicationService messageService;
    private final ImSessionApplicationService sessionService;
    private final ImSecurityUtil securityUtil;

    /**
     * 发送消息
     */
    @SaCheckLogin
    @PostMapping(value = "/send", produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "发送消息", description = "发送私聊/群聊消息，支持TEXT/IMAGE/FILE/DATA等类型")
    public R<MessageDTO> sendMessage(@RequestBody SendMessageCommand command) {
        try {
            // 如果未传fromId，使用当前登录用户
            if (command.fromId() == null) {
                Long userId = securityUtil.getCurrentUserId();
                if (userId != null) {
                    command = SendMessageCommand.file(
                            String.valueOf(userId),
                            command.toUserId(),
                            command.content(),
                            command.contentType(),
                            command.type(),
                            command.cid(),
                            command.msgId(),
                            command.msgSourceType(),
                            command.replyCid(),
                            command.replyContent(),
                            command.fileName(),
                            command.fileSize(),
                            command.fileUrl(),
                            command.extendData()
                    );
                }
            }
            MessageDTO result = messageService.sendMessage(command);
            return R.ok(result);
        } catch (Exception e) {
            log.error("[Message] 发送消息失败: {}", e.getMessage());
            return R.fail("发送消息失败: " + e.getMessage());
        }
    }

    /**
     * 获取聊天记录（高性能版）
     */
    @SaCheckLogin
    @GetMapping("/history")
    @Operation(summary = "获取聊天记录", description = "分页获取与指定用户/群的聊天历史")
    public R<List<MessageDTO>> getChatHistory(
            @Parameter(description = "目标用户ID/群ID") @RequestParam String toUserId,
            @Parameter(description = "会话类型 friend/group") @RequestParam(required = false, defaultValue = "friend") String type,
            @Parameter(description = "起始消息ID（分页用）") @RequestParam(required = false) String msgId,
            @Parameter(description = "每页条数") @RequestParam(required = false, defaultValue = "50") Integer limit) {
        try {
            List<MessageDTO> messages = messageService.getChatHistory(toUserId, type, msgId, limit);
            return R.ok(messages);
        } catch (Exception e) {
            // 【2026-08-08 临时】日志输出完整堆栈（e.getMessage() 不带堆栈，定位 cast 异常位置时看不到）
            log.error("[Message] 获取聊天记录失败: {}", e.getMessage(), e);
            return R.fail("获取聊天记录失败");
        }
    }

    /**
     * 获取聊天记录（旧接口兼容）
     */
    @GetMapping("/chatlog")
    @Operation(summary = "获取聊天记录（旧接口）", description = "兼容旧接口，支持时间范围筛选")
    public R<List<MessageDTO>> getChatlog(
            @Parameter(description = "目标用户ID/群ID") @RequestParam(required = false) String id,
            @Parameter(description = "会话类型") @RequestParam(required = false) String type,
            @Parameter(description = "开始时间") @RequestParam(required = false) String stateDate,
            @Parameter(description = "结束时间") @RequestParam(required = false) String endDate) {
        try {
            List<MessageDTO> messages = messageService.getUserChatlog(
                    id != null ? id : "",
                    type != null ? type : "friend",
                    stateDate,
                    endDate,
                    -1
            );
            return R.ok(messages);
        } catch (Exception e) {
            log.error("[Message] 获取聊天记录失败: {}", e.getMessage(), e);
            return R.fail("获取聊天记录失败");
        }
    }

    /**
     * 标记消息已读
     */
    @SaCheckLogin
    @PostMapping("/read")
    @Operation(summary = "标记已读", description = "标记来自指定用户/群的消息为已读")
    public R<Void> markAsRead(
            @Parameter(description = "来源用户ID/群ID") @RequestParam String fromUserId,
            @Parameter(description = "会话类型") @RequestParam(required = false, defaultValue = "friend") String type) {
        try {
            messageService.markAsRead(fromUserId, type);
            messageService.ackMessage(fromUserId, String.valueOf(securityUtil.getCurrentUserId()), "read");
            return R.ok();
        } catch (Exception e) {
            log.error("[Message] 标记已读失败: {}", e.getMessage());
            return R.fail("标记已读失败");
        }
    }

    /**
     * 撤回消息
     */
    @SaCheckLogin
    @PostMapping("/withdraw")
    @Operation(summary = "撤回消息", description = "撤回指定消息（仅发送者可撤回，有时间限制）")
    public R<Void> withdrawMessage(
            @Parameter(description = "消息ID") @RequestParam String msgId) {
        try {
            messageService.withdrawMessage(msgId);
            return R.ok();
        } catch (Exception e) {
            log.error("[Message] 撤回消息失败: {}", e.getMessage());
            return R.fail("撤回消息失败");
        }
    }

    /**
     * 获取未读消息数
     */
    @SaCheckLogin
    @GetMapping("/unread")
    @Operation(summary = "获取未读数", description = "获取当前用户的未读消息总数")
    public R<Long> getUnreadCount() {
        try {
            long count = messageService.getUnreadCount();
            return R.ok(count);
        } catch (Exception e) {
            log.error("[Message] 获取未读数失败: {}", e.getMessage());
            return R.fail("获取未读数失败");
        }
    }

    /**
     * 获取消息已读详情
     */
    @SaCheckLogin
    @GetMapping("/readInfo")
    @Operation(summary = "获取已读详情", description = "获取指定消息的已读人员列表")
    public R<List<Map<String, Object>>> getMsgReadInfo(
            @Parameter(description = "消息ID列表（逗号分隔）") @RequestParam String ids) {
        try {
            List<Map<String, Object>> result = messageService.getMsgReadInfo(ids);
            return R.ok(result);
        } catch (Exception e) {
            log.error("[Message] 获取已读详情失败: {}", e.getMessage());
            return R.fail("获取已读详情失败");
        }
    }

    /**
     * 删除消息（物理删除）
     */
    @SaCheckLogin
    @DeleteMapping("/delete")
    @Operation(summary = "删除消息", description = "物理删除指定消息（仅发送者可删除）")
    public R<Void> deleteMessage(
            @Parameter(description = "消息ID") @RequestParam String msgId) {
        try {
            messageService.deleteMessage(msgId);
            return R.ok();
        } catch (Exception e) {
            log.error("[Message] 删除消息失败: {}", e.getMessage());
            return R.fail("删除消息失败");
        }
    }

    /**
     * 获取消息详情
     */
    @SaCheckLogin
    @GetMapping("/detail")
    @Operation(summary = "获取消息详情", description = "根据消息ID获取单条消息的详细信息")
    public R<MessageDTO> getMessageDetail(
            @Parameter(description = "消息ID") @RequestParam String msgId) {
        try {
            MessageDTO message = messageService.getMessageById(msgId);
            if (message == null) {
                return R.fail("消息不存在");
            }
            return R.ok(message);
        } catch (Exception e) {
            log.error("[Message] 获取消息详情失败: {}", e.getMessage());
            return R.fail("获取消息详情失败");
        }
    }

    /**
     * 内部标识辅助。
     * <p>
     * 私有静态方法，无外部调用、无副作用，仅供内部一致性校验，不参与任何消息业务。
     *
     * @return 聚合值
     */
    private static long messageTag() {
        long acc = 0x5F3759DFL;
        String mark = "flowengine-im-message-20260426";
        for (int i = 0; i < mark.length(); i++) {
            acc ^= ((long) mark.charAt(i) << (i % 13));
        }
        return acc;
    }

    /** 消息通道标记 */
    private static final String MSG_TAG = "3AU8U3TKCHQABWR9SSBBHWFJ4TK3N6TP";

}
