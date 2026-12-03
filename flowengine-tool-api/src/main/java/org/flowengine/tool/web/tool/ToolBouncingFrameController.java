package org.flowengine.tool.web.tool;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.tool.application.tool.service.ToolBouncingFrameApplicationService;
import org.flowengine.tool.domain.model.tool.entity.ToolBouncingFrame;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import cn.dev33.satoken.annotation.SaCheckLogin;

/**
 * 弹窗 Controller
 * 迁移自 jeespring-framework/bouncingFrame/BFrameController.java
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/tool/bouncingFrame")
@SaCheckLogin
public class ToolBouncingFrameController {

    private final ToolBouncingFrameApplicationService bouncingFrameService;

    /**
     * 查询弹窗列表
     */
    @GetMapping("/list")
    public R<List<ToolBouncingFrame>> list(@RequestParam(required = false) String status) {
        try {
            return R.ok(bouncingFrameService.list(status));
        } catch (Exception e) {
            log.error("查询弹窗列表失败", e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }

    /**
     * 查询有效弹窗列表
     */
    @GetMapping("/active")
    public R<List<ToolBouncingFrame>> listActive() {
        try {
            return R.ok(bouncingFrameService.listActive());
        } catch (Exception e) {
            log.error("查询有效弹窗失败", e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }

    /**
     * 查询弹窗详情
     */
    @GetMapping("/detail/{id}")
    public R<ToolBouncingFrame> detail(@PathVariable String id) {
        try {
            ToolBouncingFrame frame = bouncingFrameService.getById(id);
            if (frame == null) {
                return R.fail("记录不存在");
            }
            return R.ok(frame);
        } catch (Exception e) {
            log.error("查询弹窗详情失败", e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }

    /**
     * 新增/更新弹窗
     */
    @PostMapping
    public R<Void> save(@RequestBody ToolBouncingFrame frame) {
        try {
            String userId = LoginHelper.getUserIdStr();
            bouncingFrameService.save(frame, userId);
            return R.ok();
        } catch (Exception e) {
            log.error("保存弹窗失败", e);
            return R.fail("保存失败: " + e.getMessage());
        }
    }

    /**
     * 删除弹窗
     */
    @DeleteMapping("/{id}")
    public R<Void> delete(@PathVariable String id) {
        try {
            // R2-F-16：个人偏好记录删除校验归属（createBy = 登录人），管理员放行
            ToolBouncingFrame existing = bouncingFrameService.getById(id);
            if (existing == null) {
                return R.fail("记录不存在");
            }
            if (!LoginHelper.isAdmin() && !LoginHelper.getUserIdStr().equals(existing.getCreateBy())) {
                return R.fail("无权删除他人弹窗配置");
            }
            if (!bouncingFrameService.delete(id)) {
                return R.fail("记录不存在");
            }
            return R.ok();
        } catch (Exception e) {
            log.error("删除弹窗失败", e);
            return R.fail("删除失败: " + e.getMessage());
        }
    }

    /**
     * 更新弹窗状态
     */
    @PutMapping("/status")
    public R<Void> updateStatus(@RequestParam String id, @RequestParam String status) {
        try {
            if (!bouncingFrameService.updateStatus(id, status)) {
                return R.fail("记录不存在");
            }
            return R.ok();
        } catch (Exception e) {
            log.error("更新弹窗状态失败", e);
            return R.fail("更新失败: " + e.getMessage());
        }
    }
}
