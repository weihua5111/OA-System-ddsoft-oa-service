package org.flowengine.filemanager.infrastructure.filemanager.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.filemanager.infrastructure.filemanager.persistence.FeFileCopyRulePO;

import java.util.List;

/**
 * Mapper
 */
@Mapper
public interface FeFileCopyRuleMapper {

    /**
     */
    List<FeFileCopyRulePO> selectRuleList(@Param("offset") int offset, @Param("limit") int limit);

    /**
     */
    Integer selectRuleListCount();

    /**
     */
    FeFileCopyRulePO selectById(@Param("id") Long id);

    /**
     */
    List<FeFileCopyRulePO> selectActiveRules();

    /**
     */
    FeFileCopyRulePO selectEffectiveRule();

    /**
     */
    int insert(FeFileCopyRulePO po);

    /**
     */
    int updateById(FeFileCopyRulePO po);

    /**
     */
    int deleteById(@Param("id") Long id);

    /**
     */
    List<FeFileCopyRulePO> selectByRuleType(@Param("ruleType") String ruleType);

    /**
     */
    int updateStatus(@Param("id") Long id, @Param("status") String status, @Param("updateBy") String updateBy);
}
