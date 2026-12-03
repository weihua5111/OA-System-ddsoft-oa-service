package org.flowengine.tool.web.tool;

import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.tool.application.tool.service.ToolFootprintApplicationService;
import org.flowengine.tool.domain.model.tool.entity.ToolFootprint;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import cn.dev33.satoken.annotation.SaCheckLogin;

/**
 * 浏览足迹 Controller
 * 迁移自 jeespring-framework/footprint/FootprintController.java
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/tool/footprint")
@SaCheckLogin
public class ToolFootprintController {

    private final ToolFootprintApplicationService footprintService;

    /**
     * 查询当前用户的足迹列表
     */
    @GetMapping("/list")
    public R<Map<String, Object>> list(
            @RequestParam(defaultValue = "1") int pageNo,
            @RequestParam(defaultValue = "20") int pageSize) {
        try {
            String userId = LoginHelper.getUserIdStr();
            List<ToolFootprint> list = footprintService.listByUser(userId, pageNo, pageSize);
            int total = footprintService.countByUser(userId);
            Map<String, Object> result = new HashMap<>();
            result.put("list", list);
            result.put("total", total);
            result.put("pageNo", pageNo);
            result.put("pageSize", pageSize);
            return R.ok(result);
        } catch (Exception e) {
            log.error("查询足迹列表失败", e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }

    /**
     * 记录足迹
     */
    @PostMapping
    public R<Void> save(@RequestBody ToolFootprint footprint, HttpServletRequest request) {
        try {
            footprint.setUserId(LoginHelper.getUserIdStr());
            footprint.setIp(request.getRemoteAddr());
            footprint.setUserAgent(request.getHeader("User-Agent"));
            footprintService.save(footprint);
            return R.ok();
        } catch (Exception e) {
            log.error("记录足迹失败", e);
            return R.fail("记录失败: " + e.getMessage());
        }
    }

    /**
     * 删除足迹
     */
    @DeleteMapping("/{id}")
    public R<Void> delete(@PathVariable String id) {
        try {
            if (!footprintService.delete(id)) {
                return R.fail("记录不存在");
            }
            return R.ok();
        } catch (Exception e) {
            log.error("删除足迹失败", e);
            return R.fail("删除失败: " + e.getMessage());
        }
    }

    /**
     * 清空当前用户的足迹
     */
    @DeleteMapping("/clear")
    public R<Void> clear() {
        try {
            String userId = LoginHelper.getUserIdStr();
            footprintService.deleteByUser(userId);
            return R.ok();
        } catch (Exception e) {
            log.error("清空足迹失败", e);
            return R.fail("清空失败: " + e.getMessage());
        }
    }
}
