package org.flowengine.admin.application.business.service;

import org.flowengine.admin.application.vo.PageVO;
import org.flowengine.admin.domain.model.business.entity.CmsArticle;

/**
 * CMS 文章服务
 *
 * @author 陈伟华
 */
public interface CmsArticleService {

    PageVO<CmsArticle> page(int pageNum, int pageSize, String keyword, Long columnId);

    CmsArticle getById(Long id);
}