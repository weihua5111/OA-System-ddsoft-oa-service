package org.flowengine.filemanager.infrastructure.filemanager.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.filemanager.infrastructure.filemanager.persistence.FeFileFilteringRulePO;

import java.util.List;

/**
 * 20260603-陈伟华-文件过滤规则 Mapper
 */
@Mapper
public interface FeFileFilteringRuleMapper {

    /**
     * 20260603-根据ID查询
     */
    FeFileFilteringRulePO selectById(@Param("id") Long id);

    /**
     * 20260603-根据文件ID查询规则
     */
    List<FeFileFilteringRulePO> selectByFileId(@Param("fileId") Long fileId);

    /**
     * 20260603-根据权限对象查询规则（用户/角色/部门）
     */
    List<FeFileFilteringRulePO> selectBySupportObj(@Param("supportObjId") String supportObjId,
                                                    @Param("supportObjType") String supportObjType);

    /**
     * 20260603-查询全局规则
     */
    List<FeFileFilteringRulePO> selectGlobalRules();

    /**
     * 20260603-查询用户适用的所有规则（全局规则 + 用户规则 + 角色规则 + 部门规则）
     */
    List<FeFileFilteringRulePO> selectApplicableRules(@Param("userId") String userId,
                                                      @Param("roleIds") String roleIds,
                                                      @Param("deptId") String deptId);

    /**
     * 20260603-查询单个文件的有效规则
     */
    List<FeFileFilteringRulePO> selectEffectiveRulesForFile(@Param("fileId") Long fileId);

    /**
     * 20260603-插入规则
     */
    int insert(FeFileFilteringRulePO po);

    /**
     * 20260603-更新规则
     */
    int updateById(FeFileFilteringRulePO po);

    /**
     * 20260603-逻辑删除
     */
    int deleteById(@Param("id") Long id);

    /**
     * 20260603-根据文件ID删除所有规则
     */
    int deleteByFileId(@Param("fileId") Long fileId);

    /**
     * 20260603-查询所有启用的规则
     */
    List<FeFileFilteringRulePO> selectEnabledRules();
}
