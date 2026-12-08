package org.flowengine.admin.web.home.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.home.dto.MessageDTO;
import org.flowengine.admin.application.home.dto.UnreadCountDTO;
import org.flowengine.admin.application.home.service.HomeDashboardAppService;
import org.flowengine.common.core.domain.R;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import cn.dev33.satoken.annotation.SaCheckLogin;

/**
 * 消息REST API
 *
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/fe/message")
@Tag(name = "消息管理", description = "消息相关接口")
@SaCheckLogin
public class MessageController {

    private final HomeDashboardAppService homeDashboardAppService;

    /**
     * 获取消息列表
     *
     * <p>：支持 moduleCode / functionCode 参数过滤。
     *   - moduleCode=01, functionCode=201  → 业务待办
     *   - functionCode=204                → 抄送
     *   </p>
     */
    @GetMapping("/list")
    @Operation(summary = "获取消息列表", description = "获取当前用户的消息列表")
    public R<List<MessageDTO>> getMessageList(
            @RequestParam(required = false) String readFlag,
            @RequestParam(required = false) String moduleCode,
            @RequestParam(required = false) String functionCode,
            @RequestParam(defaultValue = "1") int pageNo,
            @RequestParam(defaultValue = "20") int pageSize) {
        log.info("获取消息列表: readFlag={}, moduleCode={}, functionCode={}, pageNo={}, pageSize={}",
                readFlag, moduleCode, functionCode, pageNo, pageSize);
        List<MessageDTO> messages = homeDashboardAppService.getMessageList(readFlag, moduleCode, functionCode, pageNo, pageSize);
        return R.ok(messages);
    }

    /**
     * 获取未读消息数量
     */
    @GetMapping("/unread/count")
    @Operation(summary = "获取未读消息数量", description = "获取当前用户各类未读消息数量")
    public R<UnreadCountDTO> getUnreadCount() {
        log.info("获取未读消息数量");
        UnreadCountDTO count = homeDashboardAppService.getUnreadCount();
        return R.ok(count);
    }

    /**
     * 标记消息已读
     */
    @PutMapping("/read/{id}")
    @Operation(summary = "标记消息已读", description = "将指定消息标记为已读状态")
    public R<Void> markMessageRead(
            @Parameter(description = "消息ID") @PathVariable Long id) {
        log.info("标记消息已读: messageId={}", id);
        boolean success = homeDashboardAppService.markMessageRead(id);
        return success ? R.ok("success") : R.fail("标记失败");
    }
}
