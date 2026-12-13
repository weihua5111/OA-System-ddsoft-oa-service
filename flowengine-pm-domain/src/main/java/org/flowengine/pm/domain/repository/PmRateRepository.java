package org.flowengine.pm.domain.repository;

import org.flowengine.pm.domain.model.entity.PmRate;

import java.util.List;

/** pm_rate 仓储端口（M4 pm P1 纯化：Wrapper/IPage 不再进 domain，查询拼装下沉基础设施适配器；del_flag 过滤由实现强制追加）。 */
public interface PmRateRepository {

    PmRate selectById(Long id);

    List<PmRate> selectByIds(List<Long> ids);

    /** 全量价目表，effective_from DESC + create_time DESC（列表用） */
    List<PmRate> selectAllOrderByEffectiveFromDesc();

    /** 全量价目表（无序，工时审批内存取价用） */
    List<PmRate> selectAll();

    int insert(PmRate entity);

    /** 增量更新：patch 仅非 null 字段写库 */
    int updateById(PmRate patch);

    /** 显式逻辑删除 */
    int deleteByIds(List<Long> ids);
}
