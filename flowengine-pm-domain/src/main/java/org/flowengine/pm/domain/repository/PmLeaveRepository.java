package org.flowengine.pm.domain.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import org.flowengine.pm.domain.model.entity.PmLeave;

import java.util.List;

/** pm_leave 仓储接口（20261127-chenweihua）。wrapper 查询的 del_flag 过滤由实现强制追加。 */
public interface PmLeaveRepository {

    PmLeave selectById(Long id);

    List<PmLeave> selectByIds(List<Long> ids);

    List<PmLeave> selectList(LambdaQueryWrapper<PmLeave> wrapper);

    IPage<PmLeave> selectPage(IPage<PmLeave> page, LambdaQueryWrapper<PmLeave> wrapper);

    long selectCount(LambdaQueryWrapper<PmLeave> wrapper);

    int insert(PmLeave entity);

    /** 增量更新：patch 仅非 null 字段写库 */
    int updateById(PmLeave patch);

    /** 显式逻辑删除 */
    int deleteByIds(List<Long> ids);
}
