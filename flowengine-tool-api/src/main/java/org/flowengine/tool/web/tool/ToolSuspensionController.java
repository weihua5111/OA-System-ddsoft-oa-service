package org.flowengine.tool.web.tool;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.tool.application.tool.service.ToolSuspensionApplicationService;
import org.flowengine.tool.domain.model.tool.entity.ToolSuspension;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import cn.dev33.satoken.annotation.SaCheckLogin;

/**
 * 悬浮框 Controller
 * 迁移自 jeespring-framework/suspension/SuspensionController.java
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/tool/suspension")
@SaCheckLogin
public class ToolSuspensionController {

    private final ToolSuspensionApplicationService suspensionService;

    /**
     * 查询悬浮框列表
     */
    @GetMapping("/list")
    public R<List<ToolSuspension>> list(
            @RequestParam(required = false) String type,
            @RequestParam(required = false) String status) {
        try {
            return R.ok(suspensionService.list(type, status));
        } catch (Exception e) {
            log.error("查询悬浮框列表失败", e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }

    /**
     * 查询启用的悬浮框列表
     */
    @GetMapping("/active")
    public R<List<ToolSuspension>> listActive(@RequestParam(required = false) String type) {
        try {
            return R.ok(suspensionService.listActive(type));
        } catch (Exception e) {
            log.error("查询悬浮框失败", e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }

    /**
     * 查询悬浮框详情
     */
    @GetMapping("/detail/{id}")
    public R<ToolSuspension> detail(@PathVariable String id) {
        try {
            ToolSuspension suspension = suspensionService.getById(id);
            if (suspension == null) {
                return R.fail("记录不存在");
            }
            return R.ok(suspension);
        } catch (Exception e) {
            log.error("查询悬浮框详情失败", e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }

    /**
     * 新增/更新悬浮框
     */
    @PostMapping
    public R<Void> save(@RequestBody ToolSuspension suspension) {
        try {
            String userId = LoginHelper.getUserIdStr();
            suspensionService.save(suspension, userId);
            return R.ok();
        } catch (Exception e) {
            log.error("保存悬浮框失败", e);
            return R.fail("保存失败: " + e.getMessage());
        }
    }

    /**
     * 删除悬浮框
     */
    @DeleteMapping("/{id}")
    public R<Void> delete(@PathVariable String id) {
        try {
            // R2-F-16：个人偏好记录删除校验归属（createBy = 登录人），管理员放行
            ToolSuspension existing = suspensionService.getById(id);
            if (existing == null) {
                return R.fail("记录不存在");
            }
            if (!LoginHelper.isAdmin() && !LoginHelper.getUserIdStr().equals(existing.getCreateBy())) {
                return R.fail("无权删除他人悬浮框配置");
            }
            if (!suspensionService.delete(id)) {
                return R.fail("记录不存在");
            }
            return R.ok();
        } catch (Exception e) {
            log.error("删除悬浮框失败", e);
            return R.fail("删除失败: " + e.getMessage());
        }
    }

    /**
     * 更新悬浮框状态
     */
    @PutMapping("/status")
    public R<Void> updateStatus(@RequestParam String id, @RequestParam String status) {
        try {
            if (!suspensionService.updateStatus(id, status)) {
                return R.fail("记录不存在");
            }
            return R.ok();
        } catch (Exception e) {
            log.error("更新悬浮框状态失败", e);
            return R.fail("更新失败: " + e.getMessage());
        }
    }
}
