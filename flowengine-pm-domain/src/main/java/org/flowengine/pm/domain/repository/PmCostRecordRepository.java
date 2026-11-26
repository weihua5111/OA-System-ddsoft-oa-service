package org.flowengine.pm.domain.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import org.flowengine.pm.domain.model.entity.PmCostRecord;

import java.util.List;

/** pm_cost_record 仓储接口（20261127-chenweihua）。wrapper 查询的 del_flag 过滤由实现强制追加。 */
public interface PmCostRecordRepository {

    PmCostRecord selectById(Long id);

    List<PmCostRecord> selectByIds(List<Long> ids);

    List<PmCostRecord> selectList(LambdaQueryWrapper<PmCostRecord> wrapper);

    IPage<PmCostRecord> selectPage(IPage<PmCostRecord> page, LambdaQueryWrapper<PmCostRecord> wrapper);

    long selectCount(LambdaQueryWrapper<PmCostRecord> wrapper);

    int insert(PmCostRecord entity);

    /** 增量更新：patch 仅非 null 字段写库 */
    int updateById(PmCostRecord patch);

    /** 显式逻辑删除 */
    int deleteByIds(List<Long> ids);

    List<PmCostRecord> selectByProjectId(Long projectId);
}
