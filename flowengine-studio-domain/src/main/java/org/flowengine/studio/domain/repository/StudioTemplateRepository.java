package org.flowengine.studio.domain.repository;

import org.flowengine.studio.domain.model.entity.StudioTemplate;

import java.util.List;

/**
 * 20261216-chenweihua-Studio 本地模板仓储接口（DDD Domain 层）。
 *
 * <p>模板是租户级资产，不归属某个项目，因此没有 projectId 维度的查询。</p>
 */
public interface StudioTemplateRepository {

    /**
     * 查询可用模板列表（创建时间倒序）。
     *
     * @param scope   模板范围，空=全部
     * @param keyword 名称关键字，空=不过滤
     * @return 模板列表
     */
    List<StudioTemplate> selectList(String scope, String keyword);

    /** 批量按 ID 查询模板（用于删除前存在性校验） */
    List<StudioTemplate> selectByIds(List<Long> ids);

    /** 新增（雪花 ID 由持久化侧生成并回写实体） */
    int insert(StudioTemplate entity);

    /** 批量物理删除：模板是纯副本，删除即删行 */
    int deleteByIds(List<Long> ids);
}
