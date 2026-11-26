package org.flowengine.pm.domain.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import org.flowengine.pm.domain.model.entity.PmDocDir;

import java.util.List;

/** pm_doc_dir 仓储接口（20261127-chenweihua）。wrapper 查询的 del_flag 过滤由实现强制追加。 */
public interface PmDocDirRepository {

    PmDocDir selectById(Long id);

    List<PmDocDir> selectByIds(List<Long> ids);

    List<PmDocDir> selectList(LambdaQueryWrapper<PmDocDir> wrapper);

    IPage<PmDocDir> selectPage(IPage<PmDocDir> page, LambdaQueryWrapper<PmDocDir> wrapper);

    long selectCount(LambdaQueryWrapper<PmDocDir> wrapper);

    int insert(PmDocDir entity);

    /** 增量更新：patch 仅非 null 字段写库 */
    int updateById(PmDocDir patch);

    /** 结构整体更新：parentId/readonlyRole 需显式写 NULL（移回根/清除只读角色），updateById 非 null patch 写不了 NULL */
    int updateStructure(Long id, Long parentId, String name, Integer sortNo, String readonlyRole, String updateBy);

    /** 显式逻辑删除 */
    int deleteByIds(List<Long> ids);

    List<PmDocDir> selectByProjectId(Long projectId);
}
