package org.flowengine.wiki.domain.repository;

import org.flowengine.wiki.domain.entity.WikiSpace;

import java.util.List;

/**
 * 空间仓储端口。
 * 20261127-chenweihua：领域层只声明能力，持久化细节在 infrastructure 实现；
 * 所有查询自动排除 del_flag='1'，调用方不需要也不允许自己拼删除条件。
 */
public interface SpaceRepository {

    /** 全部未删除空间（管理端用，含停用），按 sort、id 升序 */
    List<WikiSpace> selectAll();

    /** 启用中的空间（前台用），按 sort、id 升序 */
    List<WikiSpace> selectEnabled();

    WikiSpace selectById(Long id);

    int insert(WikiSpace space);

    /** 只更新 name/description/icon/sort/status，防整行覆盖 */
    int update(WikiSpace space);

    int softDeleteById(Long id);

    /** 同名校验（excludeId 用于编辑场景排除自身） */
    boolean existsByName(String name, Long excludeId);
}
