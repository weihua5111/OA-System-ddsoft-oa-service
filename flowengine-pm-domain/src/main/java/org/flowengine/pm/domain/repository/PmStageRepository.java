package org.flowengine.pm.domain.repository;

import org.flowengine.pm.domain.model.entity.PmStage;

import java.util.List;

/** pm_stage 仓储端口（M4 pm P1 纯化：Wrapper/IPage 不再进 domain，查询拼装下沉基础设施适配器；del_flag 过滤由实现强制追加）。 */
public interface PmStageRepository {

    PmStage selectById(Long id);

    List<PmStage> selectByIds(List<Long> ids);

    /** 按项目查阶段，sort_no ASC（列表用） */
    List<PmStage> selectByProjectIdOrderBySortNo(Long projectId);

    int insert(PmStage entity);

    /** 乐观锁更新：命中 0 行即版本冲突；patch 仅非 null 字段写库 */
    int updateWithVersion(PmStage patch, Integer expectedVersion);

    /** 显式逻辑删除 */
    int deleteByIds(List<Long> ids);

    List<PmStage> selectByProjectId(Long projectId);
}
