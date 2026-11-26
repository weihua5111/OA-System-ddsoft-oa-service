package org.flowengine.pm.domain.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import org.flowengine.pm.domain.model.entity.PmComment;

import java.util.List;

/** pm_comment 仓储接口（20261127-chenweihua）。wrapper 查询的 del_flag 过滤由实现强制追加。 */
public interface PmCommentRepository {

    PmComment selectById(Long id);

    List<PmComment> selectByIds(List<Long> ids);

    List<PmComment> selectList(LambdaQueryWrapper<PmComment> wrapper);

    IPage<PmComment> selectPage(IPage<PmComment> page, LambdaQueryWrapper<PmComment> wrapper);

    long selectCount(LambdaQueryWrapper<PmComment> wrapper);

    int insert(PmComment entity);

    /** 增量更新：patch 仅非 null 字段写库 */
    int updateById(PmComment patch);

    /** 显式逻辑删除 */
    int deleteByIds(List<Long> ids);

    List<PmComment> selectByProjectId(Long projectId);
}
