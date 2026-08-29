package org.flowengine.filemanager.web.filemanager;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.filemanager.application.filemanager.service.FeFileCopyRuleService;
import org.flowengine.filemanager.infrastructure.filemanager.persistence.FeFileCopyRulePO;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 20260603-文件复制规则 Controller
 * 用于管理文件复制规则（定义旧版本文件的处理方式）
 */
@Slf4j
@RestController
@RequestMapping("/fe/file/copy-rule")
public class FeFileCopyRuleController {

    private final FeFileCopyRuleService copyRuleService;

    public FeFileCopyRuleController(FeFileCopyRuleService copyRuleService) {
        this.copyRuleService = copyRuleService;
    }

    /**
     * 20260603-获取规则列表
     * GET /fe/file/copy-rule/list
     */
    @GetMapping("/list")
    public R<Map<String, Object>> getRuleList(
            @RequestParam(required = false, defaultValue = "1") int pageNo,
            @RequestParam(required = false, defaultValue = "20") int pageSize) {
        try {
            return R.ok(copyRuleService.getRuleList(pageNo, pageSize));
        } catch (Exception e) {
            log.error("获取规则列表失败", e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }

    /**
     * 20260603-获取规则详情
     * GET /fe/file/copy-rule/get
     */
    @GetMapping("/get")
    public R<FeFileCopyRulePO> getRule(@RequestParam Long id) {
        try {
            FeFileCopyRulePO rule = copyRuleService.getRuleById(id);
            if (rule == null) {
                return R.fail("规则不存在");
            }
            return R.ok(rule);
        } catch (Exception e) {
            log.error("获取规则详情失败", e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }

    /**
     * 20260603-获取当前生效的规则
     * GET /fe/file/copy-rule/effective
     */
    @GetMapping("/effective")
    public R<FeFileCopyRulePO> getEffectiveRule() {
        try {
            return R.ok(copyRuleService.getEffectiveRule());
        } catch (Exception e) {
            log.error("获取生效规则失败", e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }

    /**
     * 20260603-获取所有启用的规则
     * GET /fe/file/copy-rule/active
     */
    @GetMapping("/active")
    public R<List<FeFileCopyRulePO>> getActiveRules() {
        try {
            return R.ok(copyRuleService.getActiveRules());
        } catch (Exception e) {
            log.error("获取启用规则失败", e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }

    /**
     * 20260603-获取指定类型的规则
     * GET /fe/file/copy-rule/type
     */
    @GetMapping("/type")
    public R<List<FeFileCopyRulePO>> getRulesByType(@RequestParam String ruleType) {
        try {
            return R.ok(copyRuleService.getRulesByType(ruleType));
        } catch (Exception e) {
            log.error("获取规则列表失败", e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }

    /**
     * 20260603-保存规则（新增或更新）
     * POST /fe/file/copy-rule/save
     */
    @PostMapping("/save")
    public R<Long> saveRule(@RequestBody FeFileCopyRulePO rule) {
        try {
            Long loginUserId = LoginHelper.getUserId();
            if (loginUserId == null) {
                return R.fail("用户未登录");
            }
            String userId = String.valueOf(loginUserId);

            Long id;
            if (rule.getId() != null) {
                // 更新
                boolean success = copyRuleService.updateRule(rule, userId);
                if (!success) {
                    return R.fail("规则不存在");
                }
                id = rule.getId();
                log.info("[文件复制规则] 更新规则: id={}, userId={}", id, userId);
            } else {
                // 新增
                id = copyRuleService.createRule(rule, userId);
                log.info("[文件复制规则] 创建规则: id={}, userId={}", id, userId);
            }
            return R.ok(id);
        } catch (Exception e) {
            log.error("保存规则失败", e);
            return R.fail("保存失败: " + e.getMessage());
        }
    }

    /**
     * 20260603-删除规则
     * POST /fe/file/copy-rule/delete
     */
    @PostMapping("/delete")
    public R<Boolean> deleteRule(@RequestParam Long id) {
        try {
            Long loginUserId = LoginHelper.getUserId();
            if (loginUserId == null) {
                return R.fail("用户未登录");
            }
            String userId = String.valueOf(loginUserId);

            boolean success = copyRuleService.deleteRule(id, userId);
            if (!success) {
                return R.fail("规则不存在");
            }
            return R.ok(true);
        } catch (Exception e) {
            log.error("删除规则失败", e);
            return R.fail("删除失败: " + e.getMessage());
        }
    }

    /**
     * 20260603-启用/禁用规则
     * POST /fe/file/copy-rule/toggle-status
     */
    @PostMapping("/toggle-status")
    public R<Boolean> toggleRuleStatus(@RequestParam Long id, @RequestParam String status) {
        try {
            Long loginUserId = LoginHelper.getUserId();
            if (loginUserId == null) {
                return R.fail("用户未登录");
            }
            String userId = String.valueOf(loginUserId);

            boolean success = copyRuleService.toggleRuleStatus(id, status, userId);
            if (!success) {
                return R.fail("规则不存在");
            }
            return R.ok(true);
        } catch (Exception e) {
            log.error("切换规则状态失败", e);
            return R.fail("操作失败: " + e.getMessage());
        }
    }

    /**
     * 20260603-应用规则（获取规则信息用于处理旧版本文件）
     * GET /fe/file/copy-rule/apply
     */
    @GetMapping("/apply")
    public R<Map<String, Object>> applyRule(@RequestParam Long fileId) {
        try {
            Long loginUserId = LoginHelper.getUserId();
            if (loginUserId == null) {
                return R.fail("用户未登录");
            }
            String userId = String.valueOf(loginUserId);

            return R.ok(copyRuleService.applyRule(fileId, userId));
        } catch (Exception e) {
            log.error("应用规则失败", e);
            return R.fail("操作失败: " + e.getMessage());
        }
    }
}
