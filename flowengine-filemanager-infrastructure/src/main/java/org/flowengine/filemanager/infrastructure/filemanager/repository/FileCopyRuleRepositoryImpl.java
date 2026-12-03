package org.flowengine.filemanager.infrastructure.filemanager.repository;

import org.flowengine.filemanager.domain.model.filemanager.aggregate.FileCopyRule;
import cn.hutool.core.bean.BeanUtil;
import lombok.RequiredArgsConstructor;
import org.flowengine.filemanager.domain.model.filemanager.repository.FileCopyRuleRepository;
import org.flowengine.filemanager.infrastructure.filemanager.mapper.FeFileCopyRuleMapper;
import org.flowengine.filemanager.infrastructure.filemanager.persistence.FeFileCopyRulePO;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Map;

/** FileCopyRuleRepository 的 infrastructure 实现。 */
@Repository
@RequiredArgsConstructor
public class FileCopyRuleRepositoryImpl implements FileCopyRuleRepository {

    private final org.flowengine.filemanager.infrastructure.filemanager.mapper.FeFileCopyRuleMapper copyRuleMapper;

    @Override
    public List<FileCopyRule> selectRuleList(int offset, int limit) {
        return copyRuleMapper.selectRuleList(offset, limit).stream().map(x -> BeanUtil.copyProperties(x, FileCopyRule.class)).toList();
    }

    @Override
    public Integer selectRuleListCount() {
        return copyRuleMapper.selectRuleListCount();
    }

    @Override
    public FileCopyRule selectById(Long id) {
        return BeanUtil.copyProperties(copyRuleMapper.selectById(id), FileCopyRule.class);
    }

    @Override
    public List<FileCopyRule> selectActiveRules() {
        return copyRuleMapper.selectActiveRules().stream().map(x -> BeanUtil.copyProperties(x, FileCopyRule.class)).toList();
    }

    @Override
    public FileCopyRule selectEffectiveRule() {
        return BeanUtil.copyProperties(copyRuleMapper.selectEffectiveRule(), FileCopyRule.class);
    }

    @Override
    public int insert(FileCopyRule po) {
        return copyRuleMapper.insert(BeanUtil.copyProperties(po, FeFileCopyRulePO.class));
    }

    @Override
    public int updateById(FileCopyRule po) {
        return copyRuleMapper.updateById(BeanUtil.copyProperties(po, FeFileCopyRulePO.class));
    }

    @Override
    public int deleteById(Long id) {
        return copyRuleMapper.deleteById(id);
    }

    @Override
    public List<FileCopyRule> selectByRuleType(String ruleType) {
        return copyRuleMapper.selectByRuleType(ruleType).stream().map(x -> BeanUtil.copyProperties(x, FileCopyRule.class)).toList();
    }

    @Override
    public int updateStatus(Long id, String status, String updateBy) {
        return copyRuleMapper.updateStatus(id, status, updateBy);
    }
}
