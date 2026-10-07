package org.flowengine.reservation.domain.repository;

import org.flowengine.reservation.domain.entity.FeRsvScene;

import java.util.List;

/**
 * 场景分类仓储。
 * 20261007-chenweihua：领域层只认这个端口，不认 Mapper。
 */
public interface FeRsvSceneRepository {

    /**
     * 按主键查场景（只查未删除）。
     *
     * @param id 场景主键
     * @return 场景实体，不存在返回 null
     */
    FeRsvScene selectById(Long id);

    /**
     * 列出全部启用场景，按 sort、id 排序。
     *
     * <p>排序带 id 次序：多个场景 sort 相同时（如都是 0）必须有确定顺序，
     * 否则分类栏会随刷新自己跳位。
     *
     * @return 场景列表
     */
    List<FeRsvScene> listEnabled();

    /**
     * 列出某父场景下的启用子场景。
     *
     * @param parentId 父场景主键
     * @return 场景列表
     */
    List<FeRsvScene> listByParentId(Long parentId);
}
