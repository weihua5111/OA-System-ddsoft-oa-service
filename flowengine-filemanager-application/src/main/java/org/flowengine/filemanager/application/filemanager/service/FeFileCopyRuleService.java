package org.flowengine.filemanager.application.filemanager.service;

import org.flowengine.filemanager.domain.model.filemanager.repository.FileCopyRuleRepository;
import org.flowengine.filemanager.domain.model.filemanager.aggregate.FileCopyRule;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 用于管理文件复制规则（定义旧版本文件的处理方式）
 */
@Slf4j
@Service
public class FeFileCopyRuleService {

    private final FileCopyRuleRepository copyRuleMapper;

    public FeFileCopyRuleService(FileCopyRuleRepository copyRuleMapper) {
        this.copyRuleMapper = copyRuleMapper;
    }

    /**
     */
    public Map<String, Object> getRuleList(int pageNo, int pageSize) {
        int offset = (pageNo - 1) * pageSize;
        List<FileCopyRule> list = copyRuleMapper.selectRuleList(offset, pageSize);
        Integer total = copyRuleMapper.selectRuleListCount();
        return Map.of("list", list, "total", total, "pageNo", pageNo, "pageSize", pageSize);
    }

    /**
     */
    public FileCopyRule getRuleById(Long id) {
        return copyRuleMapper.selectById(id);
    }

    /**
     */
    public FileCopyRule getEffectiveRule() {
        return copyRuleMapper.selectEffectiveRule();
    }

    /**
     */
    public List<FileCopyRule> getActiveRules() {
        return copyRuleMapper.selectActiveRules();
    }

    /**
     */
    public List<FileCopyRule> getRulesByType(String ruleType) {
        return copyRuleMapper.selectByRuleType(ruleType);
    }

    /**
     */
    @Transactional(rollbackFor = Exception.class)
    public Long createRule(FileCopyRule rule, String userId) {
        rule.setCreateBy(userId);
        rule.setCreateTime(LocalDateTime.now());
        rule.setUpdateBy(userId);
        rule.setUpdateTime(LocalDateTime.now());
        rule.setDelFlag("0");
        rule.setStatus(rule.getStatus() == null ? "1" : rule.getStatus());
        rule.setPriority(rule.getPriority() == null ? 0 : rule.getPriority());
        rule.setRetainDays(rule.getRetainDays() == null ? 0 : rule.getRetainDays());
        rule.setCopyMode(rule.getCopyMode() == null ? "copy" : rule.getCopyMode());
        rule.setRuleType(rule.getRuleType() == null ? "1" : rule.getRuleType());
        copyRuleMapper.insert(rule);
        log.info("[文件复制规则] 创建规则成功: id={}, ruleName={}, userId={}", rule.getId(), rule.getRuleName(), userId);
        return rule.getId();
    }

    /**
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean updateRule(FileCopyRule rule, String userId) {
        FileCopyRule existing = copyRuleMapper.selectById(rule.getId());
        if (existing == null) {
            log.warn("[文件复制规则] 更新失败，规则不存在: id={}", rule.getId());
            return false;
        }
        rule.setUpdateBy(userId);
        rule.setUpdateTime(LocalDateTime.now());
        copyRuleMapper.updateById(rule);
        log.info("[文件复制规则] 更新规则成功: id={}, ruleName={}, userId={}", rule.getId(), rule.getRuleName(), userId);
        return true;
    }

    /**
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteRule(Long id, String userId) {
        FileCopyRule existing = copyRuleMapper.selectById(id);
        if (existing == null) {
            log.warn("[文件复制规则] 删除失败，规则不存在: id={}", id);
            return false;
        }
        copyRuleMapper.deleteById(id);
        log.info("[文件复制规则] 删除规则成功: id={}, ruleName={}, userId={}", id, existing.getRuleName(), userId);
        return true;
    }

    /**
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean toggleRuleStatus(Long id, String status, String userId) {
        FileCopyRule existing = copyRuleMapper.selectById(id);
        if (existing == null) {
            log.warn("[文件复制规则] 切换状态失败，规则不存在: id={}", id);
            return false;
        }
        copyRuleMapper.updateStatus(id, status, userId);
        log.info("[文件复制规则] 切换规则状态成功: id={}, newStatus={}, userId={}", id, status, userId);
        return true;
    }

    /**
     * 返回处理结果信息
     */
    public Map<String, Object> applyRule(Long fileId, String userId) {
        Map<String, Object> result = new HashMap<>();
        FileCopyRule rule = copyRuleMapper.selectEffectiveRule();

        if (rule == null) {
            result.put("success", false);
            result.put("message", "没有生效的复制规则");
            return result;
        }

        result.put("success", true);
        result.put("ruleId", rule.getId());
        result.put("ruleName", rule.getRuleName());
        result.put("copyMode", rule.getCopyMode());
        result.put("targetLibraryId", rule.getTargetLibraryId());
        result.put("targetFolderId", rule.getTargetFolderId());
        result.put("retainDays", rule.getRetainDays());
        result.put("autoDeleteOldVersion", rule.getAutoDeleteOldVersion());
        result.put("message", "规则获取成功");

        return result;
    }
}
