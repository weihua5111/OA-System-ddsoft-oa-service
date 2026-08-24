package org.flowengine.cms.domain.model.cms.repository;

import org.flowengine.cms.domain.model.cms.entity.CmsGuestbook;
import org.flowengine.domain.Repository;

import java.util.List;

/**
 * 留言仓储接口
 */
public interface CmsGuestbookRepository extends Repository<CmsGuestbook, Long> {

    /**
     * 根据站点ID分页查询留言
     */
    List<CmsGuestbook> findBySiteId(Long siteId, int page, int size);

    /**
     * 根据审核状态查询
     */
    List<CmsGuestbook> findByAuditStatus(String auditStatus, int page, int size);

    /**
     * 批量更新删除标记
     */
    void batchUpdateDelFlag(List<Long> ids, String delFlag);

    /**
     * 查询待回复留言
     */
    List<CmsGuestbook> findPendingReply();
}