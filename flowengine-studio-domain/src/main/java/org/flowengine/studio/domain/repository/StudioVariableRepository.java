package org.flowengine.studio.domain.repository;

import org.flowengine.studio.domain.model.entity.StudioVariable;

import java.util.List;

/**
 * Studio 变量仓储（文档 34 §11.4）
 *
 * 20260923-chenweihua
 *
 * @author chenweihua
 */
public interface StudioVariableRepository {

    /** 项目全局变量 */
    List<StudioVariable> selectGlobalByProject(Long projectId);

    /** 某页页面变量 */
    List<StudioVariable> selectByPageId(Long pageId);

    StudioVariable selectById(Long id);

    int insert(StudioVariable entity);

    /**
     * 乐观锁更新。
     *
     * @return 影响行数；0 = 冲突或不存在
     */
    int updateWithRevision(StudioVariable entity);

    int deleteByIds(List<Long> ids);
}
