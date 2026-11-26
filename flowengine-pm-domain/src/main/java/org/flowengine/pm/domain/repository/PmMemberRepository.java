package org.flowengine.pm.domain.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import org.flowengine.pm.domain.model.entity.PmMember;

import java.util.List;

/** pm_member 仓储接口（20261127-chenweihua）。wrapper 查询的 del_flag 过滤由实现强制追加。 */
public interface PmMemberRepository {

    PmMember selectById(Long id);

    List<PmMember> selectByIds(List<Long> ids);

    List<PmMember> selectList(LambdaQueryWrapper<PmMember> wrapper);

    IPage<PmMember> selectPage(IPage<PmMember> page, LambdaQueryWrapper<PmMember> wrapper);

    long selectCount(LambdaQueryWrapper<PmMember> wrapper);

    int insert(PmMember entity);

    /** 增量更新：patch 仅非 null 字段写库 */
    int updateById(PmMember patch);

    /** 显式逻辑删除 */
    int deleteByIds(List<Long> ids);

    List<PmMember> selectByProjectId(Long projectId);
}
