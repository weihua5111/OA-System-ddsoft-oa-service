package org.flowengine.application.im.web;

import cn.dev33.satoken.annotation.SaCheckLogin;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.application.im.dto.AddFavoriteCommand;
import org.flowengine.application.im.dto.MessageFavoriteDTO;
import org.flowengine.application.im.service.ImFavoriteApplicationService;
import org.flowengine.common.result.R;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * IM 消息收藏 Controller
 *
 * @author 陈伟华
 */
@Slf4j
@Tag(name = "IM消息收藏接口", description = "消息收藏的增删改查")
@RequiredArgsConstructor
@RestController
@RequestMapping("/admin/im/favorite")
public class ImFavoriteController {

    private final ImFavoriteApplicationService favoriteService;

    /**
     * 添加收藏
     */
    @SaCheckLogin
    @PostMapping("/add")
    @Operation(summary = "添加收藏", description = "收藏指定消息")
    public R<Void> addFavorite(@RequestBody @Valid AddFavoriteCommand command) {
        try {
            boolean success = favoriteService.addFavorite(command.msgId());
            if (success) {
                return R.ok();
            }
            return R.fail("收藏失败");
        } catch (Exception e) {
            log.error("[Favorite] 添加收藏失败: {}", e.getMessage());
            return R.fail("添加收藏失败: " + e.getMessage());
        }
    }

    /**
     * 取消收藏
     */
    @SaCheckLogin
    @PostMapping("/remove")
    @Operation(summary = "取消收藏", description = "取消收藏指定消息")
    public R<Void> removeFavorite(
            @Parameter(description = "收藏记录ID") @RequestParam String id) {
        try {
            boolean success = favoriteService.removeFavorite(id);
            if (success) {
                return R.ok();
            }
            return R.fail("取消收藏失败");
        } catch (Exception e) {
            log.error("[Favorite] 取消收藏失败: {}", e.getMessage());
            return R.fail("取消收藏失败: " + e.getMessage());
        }
    }

    /**
     * 获取收藏列表
     */
    @SaCheckLogin
    @GetMapping("/list")
    @Operation(summary = "获取收藏列表", description = "分页获取当前用户的收藏列表")
    public R<List<MessageFavoriteDTO>> getFavoriteList(
            @Parameter(description = "页码") @RequestParam(required = false, defaultValue = "1") Integer page,
            @Parameter(description = "每页大小") @RequestParam(required = false, defaultValue = "20") Integer pageSize) {
        try {
            List<MessageFavoriteDTO> list = favoriteService.getFavoriteList(page, pageSize);
            return R.ok(list);
        } catch (Exception e) {
            log.error("[Favorite] 获取收藏列表失败: {}", e.getMessage());
            return R.fail("获取收藏列表失败");
        }
    }

    /**
     * 检查消息是否已收藏
     */
    @SaCheckLogin
    @GetMapping("/check")
    @Operation(summary = "检查收藏状态", description = "检查指定消息是否已收藏")
    public R<Boolean> checkFavorite(
            @Parameter(description = "消息ID") @RequestParam String msgId) {
        try {
            boolean favorited = favoriteService.isFavorited(msgId);
            return R.ok(favorited);
        } catch (Exception e) {
            log.error("[Favorite] 检查收藏状态失败: {}", e.getMessage());
            return R.fail("检查收藏状态失败");
        }
    }
}
