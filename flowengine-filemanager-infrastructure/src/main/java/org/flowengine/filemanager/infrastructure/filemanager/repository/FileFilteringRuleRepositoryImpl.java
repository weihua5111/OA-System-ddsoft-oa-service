package org.flowengine.filemanager.infrastructure.filemanager.repository;

import lombok.RequiredArgsConstructor;
import org.flowengine.filemanager.domain.model.filemanager.aggregate.FileFilteringRule;
import org.flowengine.filemanager.domain.model.filemanager.repository.FileFilteringRuleRepository;
import org.flowengine.filemanager.infrastructure.filemanager.mapper.FeFileFilteringRuleMapper;
import org.flowengine.filemanager.infrastructure.filemanager.persistence.FeFileFilteringRulePO;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * 文件过滤规则仓储实现。
 *
 * <p>SQL、Mapper 方法与写入字段集合均与原 {@code FeFileFilteringRuleService} 一致，
 * 仅把 PO 类型隔离在 infrastructure 内。</p>
 */
@Repository
@RequiredArgsConstructor
public class FileFilteringRuleRepositoryImpl implements FileFilteringRuleRepository {

    private final FeFileFilteringRuleMapper ruleMapper;

    @Override
    public Long save(FileFilteringRule rule) {
        FeFileFilteringRulePO po = toPO(rule);
        if (rule.getId() != null) {
            ruleMapper.updateById(po);
            return rule.getId();
        }
        ruleMapper.insert(po);
        return po.getId();
    }

    @Override
    public FileFilteringRule findById(Long id) {
        return toDomain(ruleMapper.selectById(id));
    }

    @Override
    public List<FileFilteringRule> findByFileId(Long fileId) {
        return ruleMapper.selectByFileId(fileId).stream().map(this::toDomain).toList();
    }

    @Override
    public List<FileFilteringRule> findGlobalRules() {
        return ruleMapper.selectGlobalRules().stream().map(this::toDomain).toList();
    }

    @Override
    public List<FileFilteringRule> findBySupportObj(String supportObjId, String supportObjType) {
        return ruleMapper.selectBySupportObj(supportObjId, supportObjType).stream().map(this::toDomain).toList();
    }

    @Override
    public List<FileFilteringRule> findApplicableRules(String userId, String roleIds, String deptId) {
        return ruleMapper.selectApplicableRules(userId, roleIds, deptId).stream().map(this::toDomain).toList();
    }

    @Override
    public List<FileFilteringRule> findEffectiveRulesForFile(Long fileId) {
        return ruleMapper.selectEffectiveRulesForFile(fileId).stream().map(this::toDomain).toList();
    }

    @Override
    public boolean deleteById(Long id) {
        return ruleMapper.deleteById(id) > 0;
    }

    @Override
    public void deleteByFileId(Long fileId) {
        ruleMapper.deleteByFileId(fileId);
    }

    private FileFilteringRule toDomain(FeFileFilteringRulePO po) {
        if (po == null) {
            return null;
        }
        return FileFilteringRule.builder()
                .id(po.getId())
                .fileId(po.getFileId())
                .ruleName(po.getRuleName())
                .ruleType(po.getRuleType())
                .supportObjId(po.getSupportObjId())
                .supportObjType(po.getSupportObjType())
                .filteringRule(po.getFilteringRule())
                .priority(po.getPriority())
                .enabled(po.getEnabled())
                .createBy(po.getCreateBy())
                .createTime(po.getCreateTime())
                .updateBy(po.getUpdateBy())
                .updateTime(po.getUpdateTime())
                .delFlag(po.getDelFlag())
                .build();
    }

    private FeFileFilteringRulePO toPO(FileFilteringRule rule) {
        FeFileFilteringRulePO po = new FeFileFilteringRulePO();
        po.setId(rule.getId());
        po.setFileId(rule.getFileId());
        po.setRuleName(rule.getRuleName());
        po.setRuleType(rule.getRuleType());
        po.setSupportObjId(rule.getSupportObjId());
        po.setSupportObjType(rule.getSupportObjType());
        po.setFilteringRule(rule.getFilteringRule());
        po.setPriority(rule.getPriority());
        po.setEnabled(rule.getEnabled());
        po.setCreateBy(rule.getCreateBy());
        po.setCreateTime(rule.getCreateTime());
        po.setUpdateBy(rule.getUpdateBy());
        po.setUpdateTime(rule.getUpdateTime());
        po.setDelFlag(rule.getDelFlag());
        return po;
    }
}
