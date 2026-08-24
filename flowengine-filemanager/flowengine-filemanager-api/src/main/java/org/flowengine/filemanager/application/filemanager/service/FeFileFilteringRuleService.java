package org.flowengine.filemanager.application.filemanager.service;

import cn.hutool.core.util.StrUtil;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.filemanager.application.filemanager.dto.FeFilteringRuleDTO;
import org.flowengine.filemanager.infrastructure.filemanager.mapper.FeFileFilteringRuleMapper;
import org.flowengine.filemanager.infrastructure.filemanager.persistence.FeFileFilteringRulePO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.regex.Pattern;

/**
 * 20260603-陈伟华-文件过滤规则服务
 */
@Slf4j
@Service
public class FeFileFilteringRuleService {

    private final FeFileFilteringRuleMapper ruleMapper;
    private final ObjectMapper objectMapper;

    public FeFileFilteringRuleService(FeFileFilteringRuleMapper ruleMapper) {
        this.ruleMapper = ruleMapper;
        this.objectMapper = new ObjectMapper();
    }

    /**
     * 20260603-保存或更新过滤规则
     */
    @Transactional(rollbackFor = Exception.class)
    public Long saveRule(FeFilteringRuleDTO dto, String userId) {
        FeFileFilteringRulePO po = new FeFileFilteringRulePO();
        po.setFileId(dto.getFileId());
        po.setRuleName(dto.getRuleName());
        po.setRuleType(dto.getRuleType() != null ? dto.getRuleType() : "1");
        po.setSupportObjId(dto.getSupportObjId());
        po.setSupportObjType(dto.getSupportObjType());
        po.setFilteringRule(toJsonString(dto.getRuleConfig()));
        po.setPriority(dto.getPriority() != null ? dto.getPriority() : 0);
        po.setEnabled(dto.getEnabled() != null ? dto.getEnabled() : "1");
        po.setDelFlag("0");
        po.setCreateBy(userId);
        po.setCreateTime(LocalDateTime.now());
        po.setUpdateBy(userId);
        po.setUpdateTime(LocalDateTime.now());

        if (dto.getId() != null) {
            po.setId(dto.getId());
            ruleMapper.updateById(po);
            return dto.getId();
        } else {
            ruleMapper.insert(po);
            return po.getId();
        }
    }

    /**
     * 20260603-获取过滤规则
     */
    public FeFilteringRuleDTO getRule(Long ruleId) {
        FeFileFilteringRulePO po = ruleMapper.selectById(ruleId);
        if (po == null) {
            return null;
        }
        return toDTO(po);
    }

    /**
     * 20260603-获取文件的所有规则
     */
    public List<FeFilteringRuleDTO> getRulesByFileId(Long fileId) {
        List<FeFileFilteringRulePO> list = ruleMapper.selectByFileId(fileId);
        return list.stream().map(this::toDTO).toList();
    }

    /**
     * 20260603-获取全局规则
     */
    public List<FeFilteringRuleDTO> getGlobalRules() {
        List<FeFileFilteringRulePO> list = ruleMapper.selectGlobalRules();
        return list.stream().map(this::toDTO).toList();
    }

    /**
     * 20260603-根据权限对象获取规则
     */
    public List<FeFilteringRuleDTO> getRulesBySupportObj(String supportObjId, String supportObjType) {
        List<FeFileFilteringRulePO> list = ruleMapper.selectBySupportObj(supportObjId, supportObjType);
        return list.stream().map(this::toDTO).toList();
    }

    /**
     * 20260603-删除规则
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteRule(Long ruleId) {
        return ruleMapper.deleteById(ruleId) > 0;
    }

    /**
     * 20260603-根据文件ID删除所有规则
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteRulesByFileId(Long fileId) {
        ruleMapper.deleteByFileId(fileId);
        return true;
    }

    /**
     * 20260603-应用过滤规则-检查文件是否通过过滤
     *
     * @param fileName  文件名
     * @param fileSize  文件大小（字节）
     * @param fileSuffix 文件后缀
     * @param userId    用户ID
     * @param roleIds   角色ID列表（逗号分隔）
     * @param deptId    部门ID
     * @return true=通过过滤 false=被过滤拦截
     */
    public boolean applyRules(String fileName, Long fileSize, String fileSuffix,
                             String userId, String roleIds, String deptId) {
        List<FeFileFilteringRulePO> rules = ruleMapper.selectApplicableRules(userId, roleIds, deptId);
        if (rules.isEmpty()) {
            return true;
        }

        boolean hasGlobalRule = false;
        boolean hasUserRule = false;
        boolean hasRoleRule = false;
        boolean hasDeptRule = false;

        for (FeFileFilteringRulePO rule : rules) {
            boolean isGlobal = rule.getFileId() == null;
            boolean isUser = "1".equals(rule.getSupportObjType());
            boolean isRole = "2".equals(rule.getSupportObjType());
            boolean isDept = "3".equals(rule.getSupportObjType());

            if (isGlobal) hasGlobalRule = true;
            if (isUser) hasUserRule = true;
            if (isRole) hasRoleRule = true;
            if (isDept) hasDeptRule = true;

            if (isGlobal || isUser || isRole || isDept) {
                if (!matchRule(rule, fileName, fileSize, fileSuffix)) {
                    return false;
                }
            }
        }

        if (hasGlobalRule || hasUserRule || hasRoleRule || hasDeptRule) {
            return true;
        }

        return true;
    }

    /**
     * 20260603-批量应用过滤规则-过滤文件列表
     *
     * @param files 文件列表（Map包含fileName, fileSize, fileSuffix字段）
     * @param userId 用户ID
     * @param roleIds 角色ID列表
     * @param deptId 部门ID
     * @return 通过过滤的文件列表
     */
    public List<Map<String, Object>> applyRulesToFileList(List<Map<String, Object>> files,
                                                         String userId, String roleIds, String deptId) {
        List<FeFileFilteringRulePO> rules = ruleMapper.selectApplicableRules(userId, roleIds, deptId);
        if (rules.isEmpty()) {
            return files;
        }

        return files.stream()
                .filter(file -> matchFileAgainstRules(rules, file))
                .toList();
    }

    /**
     * 20260603-批量应用过滤规则到文件ID列表
     *
     * @param fileIds 文件ID列表
     * @param userId 用户ID
     * @param roleIds 角色ID列表
     * @param deptId 部门ID
     * @return 通过过滤的文件ID列表
     */
    public List<Long> applyRulesToFileIds(List<Long> fileIds, String userId, String roleIds, String deptId) {
        List<FeFileFilteringRulePO> rules = ruleMapper.selectApplicableRules(userId, roleIds, deptId);
        if (rules.isEmpty()) {
            return fileIds;
        }

        List<Long> result = new ArrayList<>();
        for (Long fileId : fileIds) {
            List<FeFileFilteringRulePO> effectiveRules = ruleMapper.selectEffectiveRulesForFile(fileId);
            boolean passed = true;
            for (FeFileFilteringRulePO rule : effectiveRules) {
                if (!matchFileAgainstSingleRule(rule, fileId)) {
                    passed = false;
                    break;
                }
            }
            if (passed) {
                result.add(fileId);
            }
        }
        return result;
    }

    /**
     * 20260603-获取过滤失败的原因
     *
     * @param fileName 文件名
     * @param fileSize 文件大小
     * @param fileSuffix 文件后缀
     * @param userId 用户ID
     * @param roleIds 角色ID列表
     * @param deptId 部门ID
     * @return 失败原因列表
     */
    public List<String> getFilterFailureReasons(String fileName, Long fileSize, String fileSuffix,
                                                String userId, String roleIds, String deptId) {
        List<FeFileFilteringRulePO> rules = ruleMapper.selectApplicableRules(userId, roleIds, deptId);
        List<String> reasons = new ArrayList<>();

        for (FeFileFilteringRulePO rule : rules) {
            if (!matchRule(rule, fileName, fileSize, fileSuffix)) {
                String reason = buildFailureReason(rule);
                if (reason != null) {
                    reasons.add(reason);
                }
            }
        }

        return reasons;
    }

    /**
     * 20260603-校验文件是否符合过滤规则
     *
     * @param dto 过滤规则DTO
     * @param fileName 文件名
     * @param fileSize 文件大小
     * @param fileSuffix 文件后缀
     * @return true=符合规则 false=不符合规则
     */
    public boolean validateFile(FeFilteringRuleDTO dto, String fileName, Long fileSize, String fileSuffix) {
        Map<String, Object> config = dto.getRuleConfig();
        if (config == null) {
            return true;
        }

        // 检查文件类型
        if (config.containsKey("fileTypes")) {
            List<String> allowedTypes = (List<String>) config.get("fileTypes");
            if (allowedTypes != null && !allowedTypes.isEmpty()) {
                boolean typeMatch = allowedTypes.stream()
                        .anyMatch(t -> t.equalsIgnoreCase(fileSuffix));
                if (!typeMatch) {
                    return false;
                }
            }
        }

        // 检查最大文件大小
        if (config.containsKey("maxSize")) {
            Long maxSize = toLong(config.get("maxSize"));
            if (maxSize != null && maxSize > 0 && fileSize > maxSize) {
                return false;
            }
        }

        // 检查最小文件大小
        if (config.containsKey("minSize")) {
            Long minSize = toLong(config.get("minSize"));
            if (minSize != null && fileSize < minSize) {
                return false;
            }
        }

        // 检查排除的文件名模式
        if (config.containsKey("excludeNames")) {
            List<String> excludePatterns = (List<String>) config.get("excludeNames");
            if (excludePatterns != null) {
                for (String pattern : excludePatterns) {
                    if (matchesWildcard(fileName, pattern)) {
                        return false;
                    }
                }
            }
        }

        // 检查包含的文件名模式
        if (config.containsKey("includeNames")) {
            List<String> includePatterns = (List<String>) config.get("includeNames");
            if (includePatterns != null && !includePatterns.isEmpty()) {
                boolean anyMatch = includePatterns.stream()
                        .anyMatch(p -> matchesWildcard(fileName, p));
                if (!anyMatch) {
                    return false;
                }
            }
        }

        return true;
    }

    // ==================== 私有方法 ====================

    /**
     * 检查文件是否匹配规则
     */
    private boolean matchRule(FeFileFilteringRulePO rule, String fileName, Long fileSize, String fileSuffix) {
        Map<String, Object> config = parseJson(rule.getFilteringRule());
        if (config == null) {
            return true;
        }

        boolean isWhitelist = "1".equals(rule.getRuleType());

        // 白名单模式：必须符合规则才能通过
        if (isWhitelist) {
            return validateFileAgainstConfig(config, fileName, fileSize, fileSuffix);
        }
        // 黑名单模式：符合规则则被拦截
        else {
            return !validateFileAgainstConfig(config, fileName, fileSize, fileSuffix);
        }
    }

    /**
     * 验证文件是否符合配置规则
     */
    private boolean validateFileAgainstConfig(Map<String, Object> config, String fileName, Long fileSize, String fileSuffix) {
        // 检查文件类型
        if (config.containsKey("fileTypes")) {
            List<String> allowedTypes = (List<String>) config.get("fileTypes");
            if (allowedTypes != null && !allowedTypes.isEmpty()) {
                boolean typeMatch = allowedTypes.stream()
                        .anyMatch(t -> t.equalsIgnoreCase(fileSuffix));
                if (!typeMatch) {
                    return false;
                }
            }
        }

        // 检查最大文件大小
        if (config.containsKey("maxSize")) {
            Long maxSize = toLong(config.get("maxSize"));
            if (maxSize != null && maxSize > 0 && fileSize > maxSize) {
                return false;
            }
        }

        // 检查最小文件大小
        if (config.containsKey("minSize")) {
            Long minSize = toLong(config.get("minSize"));
            if (minSize != null && fileSize < minSize) {
                return false;
            }
        }

        // 检查排除的文件名模式
        if (config.containsKey("excludeNames")) {
            List<String> excludePatterns = (List<String>) config.get("excludeNames");
            if (excludePatterns != null) {
                for (String pattern : excludePatterns) {
                    if (matchesWildcard(fileName, pattern)) {
                        return false;
                    }
                }
            }
        }

        // 检查包含的文件名模式
        if (config.containsKey("includeNames")) {
            List<String> includePatterns = (List<String>) config.get("includeNames");
            if (includePatterns != null && !includePatterns.isEmpty()) {
                boolean anyMatch = includePatterns.stream()
                        .anyMatch(p -> matchesWildcard(fileName, p));
                if (!anyMatch) {
                    return false;
                }
            }
        }

        return true;
    }

    /**
     * 检查文件是否匹配规则列表
     */
    private boolean matchFileAgainstRules(List<FeFileFilteringRulePO> rules, Map<String, Object> file) {
        String fileName = (String) file.get("fileName");
        Long fileSize = file.get("fileSize") != null ? toLong(file.get("fileSize")) : 0L;
        String fileSuffix = (String) file.get("fileSuffix");

        for (FeFileFilteringRulePO rule : rules) {
            boolean isGlobal = rule.getFileId() == null;
            if (!isGlobal) {
                Long ruleFileId = rule.getFileId();
                Long fileId = file.get("id") != null ? toLong(file.get("id")) : null;
                if (fileId != null && !fileId.equals(ruleFileId)) {
                    continue;
                }
            }

            if (!matchRule(rule, fileName, fileSize, fileSuffix)) {
                return false;
            }
        }

        return true;
    }

    /**
     * 检查文件ID是否匹配单个规则
     */
    private boolean matchFileAgainstSingleRule(FeFileFilteringRulePO rule, Long fileId) {
        boolean isGlobal = rule.getFileId() == null;
        if (!isGlobal && !rule.getFileId().equals(fileId)) {
            return true;
        }
        return true;
    }

    /**
     * 构建失败原因描述
     */
    private String buildFailureReason(FeFileFilteringRulePO rule) {
        if (StrUtil.isBlank(rule.getRuleName())) {
            return null;
        }
        return "规则[" + rule.getRuleName() + "]拦截了该文件";
    }

    /**
     * 通配符匹配
     */
    private boolean matchesWildcard(String name, String pattern) {
        if (name == null || pattern == null) {
            return false;
        }

        String regex = pattern
                .replace(".", "\\.")
                .replace("*", ".*")
                .replace("?", ".");

        try {
            return Pattern.matches(regex, name);
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * 解析JSON字符串
     */
    private Map<String, Object> parseJson(String json) {
        if (StrUtil.isBlank(json)) {
            return null;
        }
        try {
            return objectMapper.readValue(json, Map.class);
        } catch (JsonProcessingException e) {
            log.warn("解析过滤规则JSON失败: {}", e.getMessage());
            return null;
        }
    }

    /**
     * 转换为JSON字符串
     */
    private String toJsonString(Map<String, Object> map) {
        if (map == null) {
            return null;
        }
        try {
            return objectMapper.writeValueAsString(map);
        } catch (JsonProcessingException e) {
            log.warn("转换过滤规则为JSON失败: {}", e.getMessage());
            return null;
        }
    }

    /**
     * PO转DTO
     */
    private FeFilteringRuleDTO toDTO(FeFileFilteringRulePO po) {
        FeFilteringRuleDTO dto = new FeFilteringRuleDTO();
        dto.setId(po.getId());
        dto.setFileId(po.getFileId());
        dto.setRuleName(po.getRuleName());
        dto.setRuleType(po.getRuleType());
        dto.setSupportObjId(po.getSupportObjId());
        dto.setSupportObjType(po.getSupportObjType());
        dto.setRuleConfig(parseJson(po.getFilteringRule()));
        dto.setPriority(po.getPriority());
        dto.setEnabled(po.getEnabled());
        dto.setCreateBy(po.getCreateBy());
        dto.setCreateTime(po.getCreateTime());
        dto.setUpdateBy(po.getUpdateBy());
        dto.setUpdateTime(po.getUpdateTime());
        return dto;
    }

    /**
     * 转换为Long
     */
    private Long toLong(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof Long) {
            return (Long) value;
        }
        if (value instanceof Integer) {
            return ((Integer) value).longValue();
        }
        if (value instanceof String) {
            try {
                return Long.parseLong((String) value);
            } catch (NumberFormatException e) {
                return null;
            }
        }
        return null;
    }
}
