package org.flowengine.filemanager.domain.model.filemanager.repository;

import org.flowengine.filemanager.domain.model.filemanager.aggregate.FileFilteringRule;

import java.util.List;

/**
 * 文件过滤规则仓储端口（domain）。
 */
public interface FileFilteringRuleRepository {

    /**
     * 新增或更新规则。
     *
     * @param rule 领域规则（带 id 时更新，否则新增）
     * @return 规则主键
     */
    Long save(FileFilteringRule rule);

    FileFilteringRule findById(Long id);

    List<FileFilteringRule> findByFileId(Long fileId);

    List<FileFilteringRule> findGlobalRules();

    List<FileFilteringRule> findBySupportObj(String supportObjId, String supportObjType);

    List<FileFilteringRule> findApplicableRules(String userId, String roleIds, String deptId);

    List<FileFilteringRule> findEffectiveRulesForFile(Long fileId);

    boolean deleteById(Long id);

    void deleteByFileId(Long fileId);
}
