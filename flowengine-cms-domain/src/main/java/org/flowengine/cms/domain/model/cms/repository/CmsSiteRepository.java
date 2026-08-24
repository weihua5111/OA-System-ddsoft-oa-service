package org.flowengine.cms.domain.model.cms.repository;

import org.flowengine.cms.domain.model.cms.entity.CmsSite;
import org.flowengine.domain.Repository;

import java.util.List;

/**
 * 站点仓储接口
 */
public interface CmsSiteRepository extends Repository<CmsSite, Long> {

    /**
     * 获取默认站点
     */
    CmsSite findDefault();

    /**
     * 根据域名查询站点
     */
    CmsSite findByDomain(String domain);

    /**
     * 查询所有站点
     */
    List<CmsSite> findAll();

    /**
     * 设为默认站点
     */
    void setDefault(Long siteId);
}