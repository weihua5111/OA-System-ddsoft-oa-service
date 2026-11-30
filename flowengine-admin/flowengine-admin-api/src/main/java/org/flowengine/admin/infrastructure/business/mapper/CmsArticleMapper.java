package org.flowengine.admin.infrastructure.business.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.admin.domain.model.business.entity.CmsArticle;

/**
 * CMS 文章 Mapper
 *
 */
@Mapper
public interface CmsArticleMapper extends BaseMapper<CmsArticle> {
}