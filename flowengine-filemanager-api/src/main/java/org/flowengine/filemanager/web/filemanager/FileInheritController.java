package org.flowengine.filemanager.web.filemanager;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.filemanager.application.filemanager.service.FeFileInheritService;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 20260401-文件权限继承 Controller
 * 实现：子文件自动继承父文件夹权限
 */
@Slf4j
@RestController
@RequestMapping("/fe/file/inherit")
public class FileInheritController {

    private final FeFileInheritService inheritService;

    public FileInheritController(FeFileInheritService inheritService) {
        this.inheritService = inheritService;
    }

    /**
     * 20260401-设置继承权限
     */
    @PostMapping("/apply")
    public R<?>  inheritPermissions(@RequestBody Map<String, Object> params) {
        try {
            String userId = String.valueOf(LoginHelper.getUserId());
            Long parentId = ((Number) params.get("parentId")).longValue();
            
            int count = inheritService.inheritPermissions(parentId, userId);
            return R.ok(count);
        } catch (Exception e) {
            log.error("设置继承权限失败", e);
            return R.fail("操作失败: " + e.getMessage());
        }
    }

    /**
     * 20260401-移除继承权限
     */
    @PostMapping("/remove")
    public R<?>  removeInheritedPermissions(@RequestBody Map<String, Object> params) {
        try {
            String userId = String.valueOf(LoginHelper.getUserId());
            Long parentId = ((Number) params.get("parentId")).longValue();
            
            int count = inheritService.removeInheritedPermissions(parentId, userId);
            return R.ok(count);
        } catch (Exception e) {
            log.error("移除继承权限失败", e);
            return R.fail("操作失败: " + e.getMessage());
        }
    }

    /**
     * 20260401-更新继承权限
     */
    @PostMapping("/update")
    public R<?>  updateInheritedPermissions(@RequestBody Map<String, Object> params) {
        try {
            String userId = String.valueOf(LoginHelper.getUserId());
            Long parentId = ((Number) params.get("parentId")).longValue();
            
            int count = inheritService.updateInheritedPermissions(parentId, userId);
            return R.ok(count);
        } catch (Exception e) {
            log.error("更新继承权限失败", e);
            return R.fail("操作失败: " + e.getMessage());
        }
    }

    /**
     * 20260401-获取继承链
     */
    @GetMapping("/chain")
    public R<?>  getInheritChain(@RequestParam Long fileId) {
        try {
            List<Long> chain = inheritService.getInheritChain(fileId);
            return R.ok(chain);
        } catch (Exception e) {
            log.error("获取继承链失败", e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }

    /**
     * 20260401-获取最终权限
     */
    @GetMapping("/final-permissions")
    public R<?>  getFinalPermissions(
            @RequestParam Long fileId,
            @RequestParam(required = false) String targetUserId,
            @RequestParam(required = false) String targetType) {
        try {
            String userId = targetUserId != null ? targetUserId : String.valueOf(LoginHelper.getUserId());
            String type = targetType != null ? targetType : "user";
            
            Map<String, Boolean> permissions = inheritService.getFinalPermissions(fileId, userId, type);
            return R.ok(permissions);
        } catch (Exception e) {
            log.error("获取最终权限失败", e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }

    /**
     * 20260401-批量设置继承权限
     */
    @PostMapping("/batch-apply")
    public R<?>  batchInheritPermissions(@RequestBody Map<String, Object> params) {
        try {
            String userId = String.valueOf(LoginHelper.getUserId());
            @SuppressWarnings("unchecked")
            List<Long> fileIds = (List<Long>) params.get("fileIds");
            
            int count = inheritService.batchInheritPermissions(fileIds, userId);
            return R.ok(count);
        } catch (Exception e) {
            log.error("批量设置继承权限失败", e);
            return R.fail("操作失败: " + e.getMessage());
        }
    }

    /**
     * 20260401-清除继承权限
     */
    @DeleteMapping("/clear")
    public R<?>  clearInheritedOnly(@RequestParam Long fileId) {
        try {
            int count = inheritService.clearInheritedOnly(fileId);
            return R.ok(count);
        } catch (Exception e) {
            log.error("清除继承权限失败", e);
            return R.fail("操作失败: " + e.getMessage());
        }
    }
}
