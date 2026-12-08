package org.flowengine.application.im.web;

import cn.dev33.satoken.annotation.SaCheckLogin;
import com.baomidou.mybatisplus.core.metadata.IPage;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.application.im.dto.AddFavoriteCommand;
import org.flowengine.application.im.dto.MessageFavoriteDTO;
import org.flowengine.application.im.service.ImFavoriteApplicationService;
import org.flowengine.common.core.domain.R;
import org.springframework.web.bind.annotation.*;

/**
 * IM 消息收藏 Controller（P1-6）
 * <p>统一走 /fe/im/favorite/*；旧 /admin/im/favorite 路径保留兼容转发。</p>
 */
@Slf4j
@Tag(name = "IM消息收藏接口", description = "消息收藏的增删改查")
@RequiredArgsConstructor
@RestController
@SaCheckLogin
@RequestMapping({"/fe/im/favorite", "/admin/im/favorite"})
public class ImFavoriteController {

    private final ImFavoriteApplicationService favoriteService;

    @PostMapping("/add")
    @Operation(summary = "添加收藏", description = "收藏指定消息")
    public R<Void> addFavorite(@RequestBody @Valid AddFavoriteCommand command) {
        try {
            boolean success = favoriteService.addFavorite(command.msgId());
            return success ? R.ok("success") : R.fail("收藏失败");
        } catch (IllegalArgumentException e) {
            return R.fail(e.getMessage());
        } catch (Exception e) {
            log.error("[Favorite] 添加收藏失败: {}", e.getMessage());
            return R.fail("添加收藏失败: " + e.getMessage());
        }
    }

    @PostMapping("/remove")
    @Operation(summary = "取消收藏", description = "按收藏记录ID取消；也可传 msgId")
    public R<Void> removeFavorite(
            @Parameter(description = "收藏记录ID") @RequestParam(required = false) String id,
            @Parameter(description = "消息ID") @RequestParam(required = false) String msgId) {
        try {
            boolean success;
            if (id != null && !id.isBlank()) {
                success = favoriteService.removeFavorite(id);
            } else if (msgId != null && !msgId.isBlank()) {
                success = favoriteService.removeFavoriteByMsgId(msgId);
            } else {
                return R.fail("id 或 msgId 不能为空");
            }
            return success ? R.ok("success") : R.fail("取消收藏失败");
        } catch (Exception e) {
            log.error("[Favorite] 取消收藏失败: {}", e.getMessage());
            return R.fail("取消收藏失败: " + e.getMessage());
        }
    }

    @GetMapping("/list")
    @Operation(summary = "获取收藏列表", description = "分页获取当前用户的收藏列表")
    public R<IPage<MessageFavoriteDTO>> getFavoriteList(
            @Parameter(description = "页码") @RequestParam(required = false, defaultValue = "1") Integer page,
            @Parameter(description = "每页大小") @RequestParam(required = false, defaultValue = "20") Integer pageSize) {
        try {
            return R.ok(favoriteService.getFavoriteList(page, pageSize));
        } catch (Exception e) {
            log.error("[Favorite] 获取收藏列表失败: {}", e.getMessage());
            return R.fail("获取收藏列表失败");
        }
    }

    @GetMapping("/check")
    @Operation(summary = "检查收藏状态", description = "检查指定消息是否已收藏")
    public R<Boolean> checkFavorite(
            @Parameter(description = "消息ID") @RequestParam String msgId) {
        try {
            return R.ok(favoriteService.isFavorited(msgId));
        } catch (Exception e) {
            log.error("[Favorite] 检查收藏状态失败: {}", e.getMessage());
            return R.fail("检查收藏状态失败");
        }
    }
}
