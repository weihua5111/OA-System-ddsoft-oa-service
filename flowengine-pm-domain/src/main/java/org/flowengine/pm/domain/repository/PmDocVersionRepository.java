package org.flowengine.pm.domain.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import org.flowengine.pm.domain.model.entity.PmDocVersion;

import java.util.List;

/** pm_doc_version 仓储接口（20261127-chenweihua）。wrapper 查询的 del_flag 过滤由实现强制追加。 */
public interface PmDocVersionRepository {

    PmDocVersion selectById(Long id);

    List<PmDocVersion> selectByIds(List<Long> ids);

    List<PmDocVersion> selectList(LambdaQueryWrapper<PmDocVersion> wrapper);

    IPage<PmDocVersion> selectPage(IPage<PmDocVersion> page, LambdaQueryWrapper<PmDocVersion> wrapper);

    long selectCount(LambdaQueryWrapper<PmDocVersion> wrapper);

    int insert(PmDocVersion entity);

    /** 增量更新：patch 仅非 null 字段写库 */
    int updateById(PmDocVersion patch);

    /** 显式逻辑删除 */
    int deleteByIds(List<Long> ids);
}
