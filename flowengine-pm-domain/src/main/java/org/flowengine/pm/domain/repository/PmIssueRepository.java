package org.flowengine.pm.domain.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import org.flowengine.pm.domain.model.entity.PmIssue;

import java.util.List;

/** pm_issue 仓储接口（20261127-chenweihua）。wrapper 查询的 del_flag 过滤由实现强制追加。 */
public interface PmIssueRepository {

    PmIssue selectById(Long id);

    List<PmIssue> selectByIds(List<Long> ids);

    List<PmIssue> selectList(LambdaQueryWrapper<PmIssue> wrapper);

    IPage<PmIssue> selectPage(IPage<PmIssue> page, LambdaQueryWrapper<PmIssue> wrapper);

    long selectCount(LambdaQueryWrapper<PmIssue> wrapper);

    int insert(PmIssue entity);

    /** 乐观锁更新：命中 0 行即版本冲突；patch 仅非 null 字段写库 */
    int updateWithVersion(PmIssue patch, Integer expectedVersion);

    /** 显式逻辑删除 */
    int deleteByIds(List<Long> ids);

    List<PmIssue> selectByProjectId(Long projectId);
}
