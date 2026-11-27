package org.flowengine.wiki.domain.repository;

import org.flowengine.wiki.domain.entity.WikiCategory;

import java.util.List;

/**
 * 目录仓储端口。
 * 20261127-chenweihua：一个空间一次取全量目录，树在应用层内存组装
 * （百级节点，避免递归 SQL 与多次往返）。
 */
public interface CategoryRepository {

    List<WikiCategory> selectBySpaceId(Long spaceId);

    WikiCategory selectById(Long id);

    List<WikiCategory> selectByIds(List<Long> ids);

    int insert(WikiCategory category);

    /** 只更新 name/sort/parentId，防整行覆盖 */
    int update(WikiCategory category);

    int softDeleteById(Long id);

    /** 是否存在未删除的子目录（有子目录禁删） */
    boolean existsChild(Long parentId);

    /** 同一父节点下重名校验（excludeId 用于编辑场景排除自身） */
    boolean existsByName(Long spaceId, Long parentId, String name, Long excludeId);

    /** 空间下的目录条数（空间删除前的空校验） */
    int countBySpaceId(Long spaceId);
}
