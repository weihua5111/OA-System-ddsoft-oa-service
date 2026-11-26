package org.flowengine.pm.domain.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import org.flowengine.pm.domain.model.entity.PmViewConfig;

import java.util.List;

/** pm_view_config 仓储接口（20261127-chenweihua）。wrapper 查询的 del_flag 过滤由实现强制追加。 */
public interface PmViewConfigRepository {

    PmViewConfig selectById(Long id);

    List<PmViewConfig> selectByIds(List<Long> ids);

    List<PmViewConfig> selectList(LambdaQueryWrapper<PmViewConfig> wrapper);

    IPage<PmViewConfig> selectPage(IPage<PmViewConfig> page, LambdaQueryWrapper<PmViewConfig> wrapper);

    long selectCount(LambdaQueryWrapper<PmViewConfig> wrapper);

    int insert(PmViewConfig entity);

    /** 增量更新：patch 仅非 null 字段写库 */
    int updateById(PmViewConfig patch);

    /** 显式逻辑删除 */
    int deleteByIds(List<Long> ids);

    List<PmViewConfig> selectByProjectId(Long projectId);
}
