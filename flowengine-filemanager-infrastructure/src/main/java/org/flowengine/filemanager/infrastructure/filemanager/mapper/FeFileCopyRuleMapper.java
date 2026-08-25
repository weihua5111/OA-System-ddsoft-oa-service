package org.flowengine.filemanager.infrastructure.filemanager.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.filemanager.infrastructure.filemanager.persistence.FeFileCopyRulePO;

import java.util.List;

/**
 * 20260603-文件复制规则 Mapper
 */
@Mapper
public interface FeFileCopyRuleMapper {

    /**
     * 20260603-分页查询规则列表
     */
    List<FeFileCopyRulePO> selectRuleList(@Param("offset") int offset, @Param("limit") int limit);

    /**
     * 20260603-查询规则列表总数
     */
    Integer selectRuleListCount();

    /**
     * 20260603-根据ID查询规则
     */
    FeFileCopyRulePO selectById(@Param("id") Long id);

    /**
     * 20260603-查询所有启用的规则（按优先级排序）
     */
    List<FeFileCopyRulePO> selectActiveRules();

    /**
     * 20260603-查询当前生效的规则（优先级最高的启用规则）
     */
    FeFileCopyRulePO selectEffectiveRule();

    /**
     * 20260603-插入规则
     */
    int insert(FeFileCopyRulePO po);

    /**
     * 20260603-更新规则
     */
    int updateById(FeFileCopyRulePO po);

    /**
     * 20260603-删除规则（逻辑删除）
     */
    int deleteById(@Param("id") Long id);

    /**
     * 20260603-根据规则类型查询规则列表
     */
    List<FeFileCopyRulePO> selectByRuleType(@Param("ruleType") String ruleType);

    /**
     * 20260603-更新规则状态
     */
    int updateStatus(@Param("id") Long id, @Param("status") String status, @Param("updateBy") String updateBy);
}
