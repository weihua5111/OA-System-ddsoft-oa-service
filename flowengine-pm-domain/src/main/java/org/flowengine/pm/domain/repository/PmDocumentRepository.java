package org.flowengine.pm.domain.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import org.flowengine.pm.domain.model.entity.PmDocument;

import java.util.List;

/** pm_document 仓储接口（20261127-chenweihua）。wrapper 查询的 del_flag 过滤由实现强制追加。 */
public interface PmDocumentRepository {

    PmDocument selectById(Long id);

    List<PmDocument> selectByIds(List<Long> ids);

    List<PmDocument> selectList(LambdaQueryWrapper<PmDocument> wrapper);

    IPage<PmDocument> selectPage(IPage<PmDocument> page, LambdaQueryWrapper<PmDocument> wrapper);

    long selectCount(LambdaQueryWrapper<PmDocument> wrapper);

    int insert(PmDocument entity);

    /** 乐观锁更新：命中 0 行即版本冲突；patch 仅非 null 字段写库 */
    int updateWithVersion(PmDocument patch, Integer expectedVersion);

    /** 显式逻辑删除 */
    int deleteByIds(List<Long> ids);

    List<PmDocument> selectByProjectId(Long projectId);
}
