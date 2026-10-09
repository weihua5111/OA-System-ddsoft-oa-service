package org.flowengine.reservation.domain.repository;

import org.flowengine.reservation.domain.common.PageResult;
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

    /**
     * 新增场景。
     *
     * @param scene 场景实体
     * @return 场景主键
     */
    Long insert(FeRsvScene scene);

    /**
     * 整行更新场景。
     *
     * @param scene 场景实体，必须带 id
     * @return 影响行数
     */
    int update(FeRsvScene scene);

    /**
     * 逻辑删除场景，带 del_flag='0' 谓词。
     *
     * @param id 场景主键
     * @return 影响行数
     */
    int deleteById(Long id);

    /**
     * 分页查场景（仅未删除），供后台管理页。
     *
     * @param pageNum  页码（从 1 开始）
     * @param pageSize 每页条数
     * @param keyword 名称/编码模糊匹配，为空则不限
     * @return 分页结果
     */
    PageResult<FeRsvScene> selectPage(int pageNum, int pageSize, String keyword);
}
