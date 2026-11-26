package org.flowengine.pm.domain.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import org.flowengine.pm.domain.model.entity.PmActivity;

import java.util.List;

/** pm_activity 仓储接口（20261127-chenweihua）。wrapper 查询的 del_flag 过滤由实现强制追加。 */
public interface PmActivityRepository {

    PmActivity selectById(Long id);

    List<PmActivity> selectByIds(List<Long> ids);

    List<PmActivity> selectList(LambdaQueryWrapper<PmActivity> wrapper);

    IPage<PmActivity> selectPage(IPage<PmActivity> page, LambdaQueryWrapper<PmActivity> wrapper);

    long selectCount(LambdaQueryWrapper<PmActivity> wrapper);

    int insert(PmActivity entity);

    /** 增量更新：patch 仅非 null 字段写库 */
    int updateById(PmActivity patch);

    List<PmActivity> selectByProjectId(Long projectId);
}
