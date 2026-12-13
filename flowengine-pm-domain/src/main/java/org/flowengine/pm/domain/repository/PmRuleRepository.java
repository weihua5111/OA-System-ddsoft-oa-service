package org.flowengine.pm.domain.repository;

import org.flowengine.pm.domain.model.entity.PmRule;

import java.util.List;

/** pm_rule 仓储端口（M4 pm P2 纯化：Wrapper/IPage 不再进 domain，查询拼装下沉基础设施适配器；del_flag 过滤由实现强制追加）。 */
public interface PmRuleRepository {

    PmRule selectById(Long id);

    List<PmRule> selectByIds(List<Long> ids);

    /** 规则引擎触发查询：project_id + enabled='1' + trigger_type 等值 */
    List<PmRule> selectEnabledByProjectIdAndTriggerType(Long projectId, String triggerType);

    int insert(PmRule entity);

    /** 乐观锁更新：命中 0 行即版本冲突；patch 仅非 null 字段写库 */
    int updateWithVersion(PmRule patch, Integer expectedVersion);

    /** 显式逻辑删除 */
    int deleteByIds(List<Long> ids);

    List<PmRule> selectByProjectId(Long projectId);
}
