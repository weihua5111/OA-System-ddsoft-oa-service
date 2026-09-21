package org.flowengine.studio.domain.repository;

import org.flowengine.studio.domain.model.entity.StudioFolder;

import java.util.List;

/**
 * Studio 画布文件夹仓储（文档 17 C9）
 *
 * @author chenweihua
 */
public interface StudioFolderRepository {

    List<StudioFolder> selectListByProject(Long projectId);

    StudioFolder selectById(Long id);

    int insert(StudioFolder entity);

    int updateById(StudioFolder entity);

    Integer selectMaxSortOrder(Long projectId);

    /** 逻辑删除文件夹 */
    int deleteByIds(List<Long> ids);

    /** 删项目时级联逻辑删除全部文件夹 */
    int deleteByProjectId(Long projectId);
}
