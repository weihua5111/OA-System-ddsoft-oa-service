package org.flowengine.pm.domain.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import org.flowengine.pm.domain.model.entity.PmCapacity;

import java.util.List;

/** pm_capacity 仓储接口（20261127-chenweihua）。wrapper 查询的 del_flag 过滤由实现强制追加。 */
public interface PmCapacityRepository {

    PmCapacity selectById(Long id);

    List<PmCapacity> selectByIds(List<Long> ids);

    List<PmCapacity> selectList(LambdaQueryWrapper<PmCapacity> wrapper);

    IPage<PmCapacity> selectPage(IPage<PmCapacity> page, LambdaQueryWrapper<PmCapacity> wrapper);

    long selectCount(LambdaQueryWrapper<PmCapacity> wrapper);

    int insert(PmCapacity entity);

    /** 增量更新：patch 仅非 null 字段写库 */
    int updateById(PmCapacity patch);

    /** 显式逻辑删除 */
    int deleteByIds(List<Long> ids);
}
