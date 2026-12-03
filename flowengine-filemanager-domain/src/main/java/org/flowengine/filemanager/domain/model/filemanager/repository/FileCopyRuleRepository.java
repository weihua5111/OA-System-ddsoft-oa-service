package org.flowengine.filemanager.domain.model.filemanager.repository;

import org.flowengine.filemanager.domain.model.filemanager.aggregate.FileCopyRule;
import java.util.List;
import java.util.Map;

/** FileCopyRuleRepository（domain 端口）。 */
public interface FileCopyRuleRepository {

    List<FileCopyRule> selectRuleList(int offset, int limit);
    Integer selectRuleListCount();
    FileCopyRule selectById(Long id);
    List<FileCopyRule> selectActiveRules();
    FileCopyRule selectEffectiveRule();
    int insert(FileCopyRule po);
    int updateById(FileCopyRule po);
    int deleteById(Long id);
    List<FileCopyRule> selectByRuleType(String ruleType);
    int updateStatus(Long id, String status, String updateBy);
}
