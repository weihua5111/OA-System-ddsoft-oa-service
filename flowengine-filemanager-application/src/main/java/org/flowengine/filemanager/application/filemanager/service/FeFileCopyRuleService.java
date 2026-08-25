package org.flowengine.filemanager.application.filemanager.service;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.filemanager.infrastructure.filemanager.mapper.FeFileCopyRuleMapper;
import org.flowengine.filemanager.infrastructure.filemanager.persistence.FeFileCopyRulePO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 20260603-文件复制规则服务
 * 用于管理文件复制规则（定义旧版本文件的处理方式）
 */
@Slf4j
@Service
public class FeFileCopyRuleService {

    private final FeFileCopyRuleMapper copyRuleMapper;

    public FeFileCopyRuleService(FeFileCopyRuleMapper copyRuleMapper) {
        this.copyRuleMapper = copyRuleMapper;
    }

    /**
     * 20260603-获取规则列表（分页）
     */
    public Map<String, Object> getRuleList(int pageNo, int pageSize) {
        int offset = (pageNo - 1) * pageSize;
        List<FeFileCopyRulePO> list = copyRuleMapper.selectRuleList(offset, pageSize);
        Integer total = copyRuleMapper.selectRuleListCount();
        return Map.of("list", list, "total", total, "pageNo", pageNo, "pageSize", pageSize);
    }

    /**
     * 20260603-获取规则详情
     */
    public FeFileCopyRulePO getRuleById(Long id) {
        return copyRuleMapper.selectById(id);
    }

    /**
     * 20260603-获取当前生效的规则
     */
    public FeFileCopyRulePO getEffectiveRule() {
        return copyRuleMapper.selectEffectiveRule();
    }

    /**
     * 20260603-获取所有启用的规则
     */
    public List<FeFileCopyRulePO> getActiveRules() {
        return copyRuleMapper.selectActiveRules();
    }

    /**
     * 20260603-获取指定类型的规则列表
     */
    public List<FeFileCopyRulePO> getRulesByType(String ruleType) {
        return copyRuleMapper.selectByRuleType(ruleType);
    }

    /**
     * 20260603-创建规则
     */
    @Transactional(rollbackFor = Exception.class)
    public Long createRule(FeFileCopyRulePO rule, String userId) {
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
     * 20260603-更新规则
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean updateRule(FeFileCopyRulePO rule, String userId) {
        FeFileCopyRulePO existing = copyRuleMapper.selectById(rule.getId());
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
     * 20260603-删除规则
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteRule(Long id, String userId) {
        FeFileCopyRulePO existing = copyRuleMapper.selectById(id);
        if (existing == null) {
            log.warn("[文件复制规则] 删除失败，规则不存在: id={}", id);
            return false;
        }
        copyRuleMapper.deleteById(id);
        log.info("[文件复制规则] 删除规则成功: id={}, ruleName={}, userId={}", id, existing.getRuleName(), userId);
        return true;
    }

    /**
     * 20260603-启用/禁用规则
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean toggleRuleStatus(Long id, String status, String userId) {
        FeFileCopyRulePO existing = copyRuleMapper.selectById(id);
        if (existing == null) {
            log.warn("[文件复制规则] 切换状态失败，规则不存在: id={}", id);
            return false;
        }
        copyRuleMapper.updateStatus(id, status, userId);
        log.info("[文件复制规则] 切换规则状态成功: id={}, newStatus={}, userId={}", id, status, userId);
        return true;
    }

    /**
     * 20260603-应用规则处理旧版本文件
     * 返回处理结果信息
     */
    public Map<String, Object> applyRule(Long fileId, String userId) {
        Map<String, Object> result = new HashMap<>();
        FeFileCopyRulePO rule = copyRuleMapper.selectEffectiveRule();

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
