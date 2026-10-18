package org.flowengine.filemanager.web.filemanager;

import cn.dev33.satoken.stp.StpUtil;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.filemanager.application.filemanager.service.FeFileInheritService;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 20260401-文件权限继承 Controller
 * 实现：子文件自动继承父文件夹权限
 *
 * <p><b>20261018 安全加固（F-12）</b>：{@code /final-permissions} 的 {@code targetUserId}
 * 由调用方自由指定，任意登录用户可查「他人对某文件的最终权限」——权限位本身属于
 * 敏感信息（能读出某人对某文件是否可读/可写/可删，可用于踩点）。现限定为
 * 「本人 或 持有 file:permission:query 的管理者」。
 */
@Slf4j
@RestController
@RequestMapping("/fe/file/inherit")
public class FileInheritController {

    /** 查询他人文件权限所需的权限码。 */
    private static final String PERMISSION_QUERY_PERM = "file:permission:query";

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
            String userId = LoginHelper.getUserIdStr();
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
            String userId = LoginHelper.getUserIdStr();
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
            String userId = LoginHelper.getUserIdStr();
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
            String currentUserId = LoginHelper.getUserIdStr();
            if (currentUserId == null) {
                return R.fail("未获取到登录用户信息");
            }
            String userId = currentUserId;
            if (targetUserId != null && !targetUserId.equals(currentUserId)) {
                // 20261018（F-12）：查他人权限位需管理权限，避免权限信息被任意登录用户枚举
                if (!StpUtil.hasPermission(PERMISSION_QUERY_PERM)) {
                    return R.fail("无权查询其他用户的文件权限");
                }
                userId = targetUserId;
            }
            String type = targetType != null ? targetType : "user";

            Map<String, Boolean> permissions = inheritService.getFinalPermissions(fileId, userId, type);
            return R.ok(permissions);
        } catch (ServiceException e) {
            throw e;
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
            String userId = LoginHelper.getUserIdStr();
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
            // ✅ R2-C 审计 C-12：传登录态，Service 内校验文件归属
            String userId = LoginHelper.getUserIdStr();
            int count = inheritService.clearInheritedOnly(fileId, userId);
            return R.ok(count);
        } catch (Exception e) {
            log.error("清除继承权限失败", e);
            return R.fail("操作失败: " + e.getMessage());
        }
    }
}
