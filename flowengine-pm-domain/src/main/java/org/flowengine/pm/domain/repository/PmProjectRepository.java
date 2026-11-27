package org.flowengine.pm.domain.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import org.flowengine.pm.domain.model.entity.PmProject;

import java.util.List;

/** pm_project 仓储接口（20261127-chenweihua）。wrapper 查询的 del_flag 过滤由实现强制追加。 */
public interface PmProjectRepository {

    PmProject selectById(Long id);

    List<PmProject> selectByIds(List<Long> ids);

    List<PmProject> selectList(LambdaQueryWrapper<PmProject> wrapper);

    IPage<PmProject> selectPage(IPage<PmProject> page, LambdaQueryWrapper<PmProject> wrapper);

    long selectCount(LambdaQueryWrapper<PmProject> wrapper);

    int insert(PmProject entity);

    /** 乐观锁更新：命中 0 行即版本冲突；patch 仅非 null 字段写库 */
    int updateWithVersion(PmProject patch, Integer expectedVersion);

    /** 显式逻辑删除 */
    int deleteByIds(List<Long> ids);

    /** 回收站鉴权用：含已逻辑删项目（项目批次删除后成员同批被删，常规查询无法判负责人） */
    PmProject selectByIdIncludeDeleted(Long id);

    /** 同编号前缀的项目（含已删行）：编号分配取历史最大值，删除不回收单号 */
    List<PmProject> selectByCodePrefixIncludeDeleted(String prefix);

    /** 回收站列表用：我负责的项目（含已逻辑删），仅取鉴权/展示所需轻量列 */
    List<PmProject> selectByManagerIdIncludeDeleted(Long managerId);
}
