package org.flowengine.pm.domain.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import org.flowengine.pm.domain.model.entity.PmRate;

import java.util.List;

/** pm_rate 仓储接口（20261127-chenweihua）。wrapper 查询的 del_flag 过滤由实现强制追加。 */
public interface PmRateRepository {

    PmRate selectById(Long id);

    List<PmRate> selectByIds(List<Long> ids);

    List<PmRate> selectList(LambdaQueryWrapper<PmRate> wrapper);

    IPage<PmRate> selectPage(IPage<PmRate> page, LambdaQueryWrapper<PmRate> wrapper);

    long selectCount(LambdaQueryWrapper<PmRate> wrapper);

    int insert(PmRate entity);

    /** 增量更新：patch 仅非 null 字段写库 */
    int updateById(PmRate patch);

    /** 显式逻辑删除 */
    int deleteByIds(List<Long> ids);
}
