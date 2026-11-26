package org.flowengine.pm.domain.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import org.flowengine.pm.domain.model.entity.PmBaselineItem;

import java.util.List;

/** pm_baseline_item 仓储接口（20261127-chenweihua）。wrapper 查询的 del_flag 过滤由实现强制追加。 */
public interface PmBaselineItemRepository {

    PmBaselineItem selectById(Long id);

    List<PmBaselineItem> selectByIds(List<Long> ids);

    List<PmBaselineItem> selectList(LambdaQueryWrapper<PmBaselineItem> wrapper);

    IPage<PmBaselineItem> selectPage(IPage<PmBaselineItem> page, LambdaQueryWrapper<PmBaselineItem> wrapper);

    long selectCount(LambdaQueryWrapper<PmBaselineItem> wrapper);

    int insert(PmBaselineItem entity);

    /** 增量更新：patch 仅非 null 字段写库 */
    int updateById(PmBaselineItem patch);

    /** 显式逻辑删除 */
    int deleteByIds(List<Long> ids);

    List<PmBaselineItem> selectByProjectId(Long projectId);
}
