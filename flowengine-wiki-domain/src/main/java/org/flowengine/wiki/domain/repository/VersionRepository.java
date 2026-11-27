package org.flowengine.wiki.domain.repository;

import org.flowengine.wiki.domain.entity.WikiVersion;

import java.util.List;

/**
 * 文档版本仓储端口。
 * 20261127-chenweihua：(article_id, version_no) 局部唯一，重复落快照直接撞唯一索引，
 * 天然防止并发编辑写出同一个版本号。
 */
public interface VersionRepository {

    /** 某文档的全部版本，按版本号倒序 */
    List<WikiVersion> selectByArticleId(Long articleId);

    WikiVersion selectByNo(Long articleId, Integer versionNo);

    int insert(WikiVersion version);
}
