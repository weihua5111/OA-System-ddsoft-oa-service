package org.flowengine.application.im.web;

import cn.dev33.satoken.annotation.SaCheckLogin;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.application.im.dto.AnnouncementDTO;
import org.flowengine.application.im.service.ImGroupAnnouncementService;
import org.flowengine.common.core.domain.R;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 群公告Controller
 */
@Slf4j
@Tag(name = "IM群公告", description = "群公告管理")
@Validated
@RequiredArgsConstructor
@RestController
@RequestMapping("/fe/im/announcement")
public class ImGroupAnnouncementController {

    private final ImGroupAnnouncementService announcementService;

    @SaCheckLogin
    @PostMapping("/publish")
    @Operation(summary = "发布群公告", description = "群主或管理员发布群公告")
    public R<String> publish(
            @Parameter(description = "群ID") @RequestParam String groupId,
            @Parameter(description = "公告内容") @RequestParam String content) {
        try {
            // 20261227-chenweihua：返回已落库公告 ID，调用方据此继续查详情/已读/删除
            return R.ok(announcementService.publish(groupId, content));
        } catch (Exception e) {
            log.error("[Announcement] 发布失败: {}", e.getMessage());
            return R.fail(e.getMessage());
        }
    }

    @SaCheckLogin
    @GetMapping("/list")
    @Operation(summary = "群公告列表", description = "获取群的所有公告")
    public R<List<AnnouncementDTO>> list(
            @Parameter(description = "群ID") @RequestParam String groupId) {
        try {
            return R.ok(announcementService.list(groupId));
        } catch (Exception e) {
            log.error("[Announcement] 获取列表失败: {}", e.getMessage());
            return R.fail("获取失败");
        }
    }

    @SaCheckLogin
    @GetMapping("/detail")
    @Operation(summary = "公告详情", description = "查看公告详情")
    public R<AnnouncementDTO> detail(
            @Parameter(description = "公告ID") @RequestParam String id) {
        try {
            return R.ok(announcementService.detail(id));
        } catch (Exception e) {
            log.error("[Announcement] 获取详情失败: {}", e.getMessage());
            return R.fail("获取失败");
        }
    }

    /**
     * 标记公告已读（幂等）
     */
    @SaCheckLogin
    @PostMapping("/read")
    @Operation(summary = "标记公告已读", description = "群成员查看公告后标记已读，重复调用不会重复计数")
    public R<Void> markRead(
            @Parameter(description = "群ID") @RequestParam String groupId,
            @Parameter(description = "公告ID") @RequestParam String announcementId) {
        try {
            announcementService.markRead(groupId, announcementId);
            return R.ok("success");
        } catch (Exception e) {
            log.error("[Announcement] 标记已读失败: {}", e.getMessage());
            return R.fail(e.getMessage());
        }
    }

    @SaCheckLogin
    @DeleteMapping("/delete")
    @Operation(summary = "删除公告", description = "群主或管理员删除公告")
    public R<Void> delete(
            @Parameter(description = "公告ID") @RequestParam String id) {
        try {
            announcementService.delete(id);
            return R.ok("success");
        } catch (Exception e) {
            log.error("[Announcement] 删除失败: {}", e.getMessage());
            return R.fail(e.getMessage());
        }
    }
}
