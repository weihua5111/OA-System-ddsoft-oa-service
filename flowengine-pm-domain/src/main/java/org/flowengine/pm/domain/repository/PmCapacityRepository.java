package org.flowengine.pm.domain.repository;

import java.util.Collection;
import org.flowengine.pm.domain.model.entity.PmCapacity;

import java.util.List;

/** pm_capacity 仓储端口（M4 pm P1 纯化：Wrapper/IPage 不再进 domain，查询拼装下沉基础设施适配器；del_flag 过滤由实现强制追加）。 */
public interface PmCapacityRepository {

    PmCapacity selectById(Long id);

    List<PmCapacity> selectByIds(List<Long> ids);

    /** 按成员查容量设置（一人一行，调用方取首条） */
    List<PmCapacity> selectByUserId(Long userId);

    /** 按成员清单批量查（负载归集用；in 拼装口径与纯化前一致，不加空清单守卫） */
    List<PmCapacity> selectByUserIds(Collection<Long> userIds);

    /** 全量列表（全员名单用） */
    List<PmCapacity> selectAll();

    int insert(PmCapacity entity);

    /** 增量更新：patch 仅非 null 字段写库 */
    int updateById(PmCapacity patch);

    /** 显式逻辑删除 */
    int deleteByIds(List<Long> ids);
}
