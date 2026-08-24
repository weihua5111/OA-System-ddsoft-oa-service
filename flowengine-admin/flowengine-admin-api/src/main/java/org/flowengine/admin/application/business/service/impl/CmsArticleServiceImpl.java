package org.flowengine.admin.application.business.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.business.service.CmsArticleService;
import org.flowengine.admin.application.vo.PageVO;
import org.flowengine.admin.domain.model.business.entity.CmsArticle;
import org.flowengine.admin.infrastructure.business.mapper.CmsArticleMapper;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

/**
 * CMS 文章服务实现
 *
 * @author 陈伟华
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CmsArticleServiceImpl implements CmsArticleService {

    private final CmsArticleMapper mapper;

    @Override
    public PageVO<CmsArticle> page(int pageNum, int pageSize, String keyword, Long columnId) {
        Page<CmsArticle> page = new Page<>(pageNum, pageSize);
        LambdaQueryWrapper<CmsArticle> wrapper = new LambdaQueryWrapper<>();
        wrapper.like(StringUtils.hasText(keyword), CmsArticle::getTitle, keyword)
               .eq(columnId != null, CmsArticle::getColumnId, columnId)
               .eq(CmsArticle::getStatus, CmsArticle.STATUS_PUBLISHED)
               .orderByDesc(CmsArticle::getPublishDate);
        Page<CmsArticle> result = mapper.selectPage(page, wrapper);
        return PageVO.of(result.getRecords(), result.getTotal(), (long) pageNum, (long) pageSize);
    }

    @Override
    public CmsArticle getById(Long id) {
        return mapper.selectById(id);
    }
}