package org.flowengine.pm.domain.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import org.flowengine.pm.domain.model.entity.PmAttachment;

import java.util.List;

/** pm_attachment 仓储接口（20261127-chenweihua）。wrapper 查询的 del_flag 过滤由实现强制追加。 */
public interface PmAttachmentRepository {

    PmAttachment selectById(Long id);

    List<PmAttachment> selectByIds(List<Long> ids);

    List<PmAttachment> selectList(LambdaQueryWrapper<PmAttachment> wrapper);

    IPage<PmAttachment> selectPage(IPage<PmAttachment> page, LambdaQueryWrapper<PmAttachment> wrapper);

    long selectCount(LambdaQueryWrapper<PmAttachment> wrapper);

    int insert(PmAttachment entity);

    /** 增量更新：patch 仅非 null 字段写库 */
    int updateById(PmAttachment patch);

    /** 显式逻辑删除 */
    int deleteByIds(List<Long> ids);

    List<PmAttachment> selectByProjectId(Long projectId);
}
