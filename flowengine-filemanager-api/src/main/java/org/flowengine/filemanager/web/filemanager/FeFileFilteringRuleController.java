package org.flowengine.filemanager.web.filemanager;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.filemanager.application.filemanager.dto.FeFilteringRuleDTO;
import org.flowengine.filemanager.application.filemanager.service.FeFileFilteringRuleService;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 20260603-陈伟华-文件过滤规则 Controller
 */
@Slf4j
@RestController
@RequestMapping("/fe/file/filtering")
public class FeFileFilteringRuleController {

    private final FeFileFilteringRuleService ruleService;

    public FeFileFilteringRuleController(FeFileFilteringRuleService ruleService) {
        this.ruleService = ruleService;
    }

    /**
     * 20260603-保存过滤规则
     *
     * @param dto 过滤规则DTO
     */
    @PostMapping("/save")
    public R<Long> saveRule(@RequestBody FeFilteringRuleDTO dto) {
        try {
            String userId = String.valueOf(LoginHelper.getUserId());
            Long ruleId = ruleService.saveRule(dto, userId);
            return R.ok(ruleId);
        } catch (Exception e) {
            log.error("保存过滤规则失败", e);
            return R.fail("保存失败: " + e.getMessage());
        }
    }

    /**
     * 20260603-获取过滤规则
     *
     * @param ruleId 规则ID
     */
    @GetMapping("/get")
    public R<FeFilteringRuleDTO> getRule(@RequestParam Long ruleId) {
        try {
            FeFilteringRuleDTO rule = ruleService.getRule(ruleId);
            if (rule == null) {
                return R.fail("规则不存在");
            }
            return R.ok(rule);
        } catch (Exception e) {
            log.error("获取过滤规则失败", e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }

    /**
     * 20260603-获取文件的所有规则
     *
     * @param fileId 文件ID（可选，为空表示获取全局规则）
     */
    @GetMapping("/list")
    public R<List<FeFilteringRuleDTO>> getRules(@RequestParam(required = false) Long fileId) {
        try {
            List<FeFilteringRuleDTO> rules;
            if (fileId != null) {
                rules = ruleService.getRulesByFileId(fileId);
            } else {
                rules = ruleService.getGlobalRules();
            }
            return R.ok(rules);
        } catch (Exception e) {
            log.error("获取过滤规则列表失败", e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }

    /**
     * 20260603-根据权限对象获取规则
     *
     * @param supportObjId 权限对象ID
     * @param supportObjType 权限对象类型: 1=用户 2=角色 3=部门
     */
    @GetMapping("/list/by-obj")
    public R<List<FeFilteringRuleDTO>> getRulesByObj(
            @RequestParam String supportObjId,
            @RequestParam String supportObjType) {
        try {
            List<FeFilteringRuleDTO> rules = ruleService.getRulesBySupportObj(supportObjId, supportObjType);
            return R.ok(rules);
        } catch (Exception e) {
            log.error("根据权限对象获取规则失败", e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }

    /**
     * 20260603-删除过滤规则
     *
     * @param ruleId 规则ID
     */
    @PostMapping("/delete")
    public R<Boolean> deleteRule(@RequestParam Long ruleId) {
        try {
            boolean success = ruleService.deleteRule(ruleId);
            return R.ok(success);
        } catch (Exception e) {
            log.error("删除过滤规则失败", e);
            return R.fail("删除失败: " + e.getMessage());
        }
    }

    /**
     * 20260603-根据文件ID删除所有规则
     *
     * @param fileId 文件ID
     */
    @PostMapping("/delete/by-file")
    public R<Boolean> deleteRulesByFileId(@RequestParam Long fileId) {
        try {
            ruleService.deleteRulesByFileId(fileId);
            return R.ok(true);
        } catch (Exception e) {
            log.error("删除文件规则失败", e);
            return R.fail("删除失败: " + e.getMessage());
        }
    }

    /**
     * 20260603-应用过滤规则-检查文件是否通过
     *
     * @param fileName 文件名
     * @param fileSize 文件大小（字节）
     * @param fileSuffix 文件后缀
     * @param roleIds 角色ID列表（逗号分隔）
     * @param deptId 部门ID
     */
    @GetMapping("/apply/check")
    public R<Map<String, Object>> checkFile(
            @RequestParam String fileName,
            @RequestParam Long fileSize,
            @RequestParam(required = false) String fileSuffix,
            @RequestParam(required = false) String roleIds,
            @RequestParam(required = false) String deptId) {
        try {
            String userId = String.valueOf(LoginHelper.getUserId());
            boolean passed = ruleService.applyRules(fileName, fileSize, fileSuffix, userId, roleIds, deptId);

            Map<String, Object> result = new java.util.HashMap<>();
            result.put("passed", passed);
            result.put("fileName", fileName);

            if (!passed) {
                List<String> reasons = ruleService.getFilterFailureReasons(fileName, fileSize, fileSuffix, userId, roleIds, deptId);
                result.put("reasons", reasons);
            }

            return R.ok(result);
        } catch (Exception e) {
            log.error("检查文件过滤规则失败", e);
            return R.fail("检查失败: " + e.getMessage());
        }
    }

    /**
     * 20260603-批量应用过滤规则到文件列表
     *
     * @param files 文件列表（每个文件包含fileName, fileSize, fileSuffix字段）
     * @param roleIds 角色ID列表（逗号分隔）
     * @param deptId 部门ID
     */
    @PostMapping("/apply/batch")
    public R<Map<String, Object>> applyRulesBatch(
            @RequestBody Map<String, Object> request) {
        try {
            @SuppressWarnings("unchecked")
            List<Map<String, Object>> files = (List<Map<String, Object>>) request.get("files");
            String roleIds = (String) request.get("roleIds");
            String deptId = (String) request.get("deptId");

            String userId = String.valueOf(LoginHelper.getUserId());
            List<Map<String, Object>> passedFiles = ruleService.applyRulesToFileList(files, userId, roleIds, deptId);

            Map<String, Object> result = new java.util.HashMap<>();
            result.put("total", files.size());
            result.put("passed", passedFiles.size());
            result.put("filtered", files.size() - passedFiles.size());
            result.put("files", passedFiles);

            return R.ok(result);
        } catch (Exception e) {
            log.error("批量应用过滤规则失败", e);
            return R.fail("应用失败: " + e.getMessage());
        }
    }

    /**
     * 20260603-获取过滤失败原因
     *
     * @param fileName 文件名
     * @param fileSize 文件大小
     * @param fileSuffix 文件后缀
     */
    @GetMapping("/apply/reasons")
    public R<List<String>> getFilterReasons(
            @RequestParam String fileName,
            @RequestParam Long fileSize,
            @RequestParam(required = false) String fileSuffix) {
        try {
            String userId = String.valueOf(LoginHelper.getUserId());
            List<String> reasons = ruleService.getFilterFailureReasons(fileName, fileSize, fileSuffix, userId, null, null);
            return R.ok(reasons);
        } catch (Exception e) {
            log.error("获取过滤失败原因失败", e);
            return R.fail("查询失败: " + e.getMessage());
        }
    }
}
