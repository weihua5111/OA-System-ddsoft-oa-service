package org.flowengine.reservation.domain.repository;

import org.flowengine.reservation.domain.entity.FeRsvResourceTag;

import java.util.List;

/**
 * 资源标签仓储。
 * 20261007-chenweihua：派单能力匹配读 (tag_type, tag_value) 组合，
 * 后台管理读 resource_id 维度，两条读路径分开暴露。
 */
public interface FeRsvResourceTagRepository {

    /**
     * 按资源列出全部标签。
     *
     * @param resourceId 资源主键
     * @return 标签列表，按 tag_type、tag_value 升序
     */
    List<FeRsvResourceTag> listByResourceId(Long resourceId);

    /**
     * 按标签类型+值反查资源标签（派单能力匹配入口）。
     *
     * @param tagType   标签类型
     * @param tagValue  标签值
     * @return 匹配的标签行列表
     */
    List<FeRsvResourceTag> listByPair(String tagType, String tagValue);

    /**
     * 新增标签。
     *
     * @param tag 标签实体
     * @return 影响行数
     */
    int insert(FeRsvResourceTag tag);

    /**
     * 按资源物理删除全部标签（保存时全量替换用）。
     *
     * @param resourceId 资源主键
     * @return 影响行数
     */
    int deleteByResourceId(Long resourceId);

    /**
     * 按主键物理删除标签。
     *
     * @param id 标签主键
     * @return 影响行数
     */
    int deleteById(Long id);
}