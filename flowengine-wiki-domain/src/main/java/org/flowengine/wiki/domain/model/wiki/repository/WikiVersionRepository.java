package org.flowengine.wiki.domain.model.wiki.repository;

import org.flowengine.wiki.domain.model.wiki.entity.WikiVersion;
import org.flowengine.domain.Repository;

import java.util.List;

/**
 * 词条版本仓储接口
 */
public interface WikiVersionRepository extends Repository<WikiVersion, Long> {

    /**
     * 根据词条ID查询版本历史
     */
    List<WikiVersion> findByArticleId(Long articleId);

    /**
     * 根据词条ID查询最新版本
     */
    WikiVersion findLatestByArticleId(Long articleId);

    /**
     * 根据词条ID和版本号查询
     */
    WikiVersion findByArticleIdAndVersion(Long articleId, Integer version);

    /**
     * 查询用户修改的版本列表
     */
    List<WikiVersion> findByUserId(Long userId, int page, int size);

    /**
     * 统计用户修改词条数量
     */
    long countByUserId(Long userId);
}
