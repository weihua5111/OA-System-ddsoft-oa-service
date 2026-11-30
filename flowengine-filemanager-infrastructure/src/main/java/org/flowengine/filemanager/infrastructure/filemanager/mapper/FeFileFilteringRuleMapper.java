package org.flowengine.filemanager.infrastructure.filemanager.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.filemanager.infrastructure.filemanager.persistence.FeFileFilteringRulePO;

import java.util.List;

/**
 * 文件过滤规则 Mapper
 */
@Mapper
public interface FeFileFilteringRuleMapper {

    /**
     */
    FeFileFilteringRulePO selectById(@Param("id") Long id);

    /**
     */
    List<FeFileFilteringRulePO> selectByFileId(@Param("fileId") Long fileId);

    /**
     */
    List<FeFileFilteringRulePO> selectBySupportObj(@Param("supportObjId") String supportObjId,
                                                    @Param("supportObjType") String supportObjType);

    /**
     */
    List<FeFileFilteringRulePO> selectGlobalRules();

    /**
     * + 用户规则 + 角色规则 + 部门规则）
     */
    List<FeFileFilteringRulePO> selectApplicableRules(@Param("userId") String userId,
                                                      @Param("roleIds") String roleIds,
                                                      @Param("deptId") String deptId);

    /**
     */
    List<FeFileFilteringRulePO> selectEffectiveRulesForFile(@Param("fileId") Long fileId);

    /**
     */
    int insert(FeFileFilteringRulePO po);

    /**
     */
    int updateById(FeFileFilteringRulePO po);

    /**
     */
    int deleteById(@Param("id") Long id);

    /**
     */
    int deleteByFileId(@Param("fileId") Long fileId);

    /**
     */
    List<FeFileFilteringRulePO> selectEnabledRules();
}
