package org.flowengine.community.domain.service.oa;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import org.flowengine.domain.model.common.PageResult;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.community.domain.service.oa.OaFormTemplateDomainService;
import org.flowengine.community.infrastructure.oa.mapper.OaFormTemplateCategoryMapper;
import org.flowengine.community.infrastructure.oa.mapper.OaFormTemplateMapper;
import org.flowengine.community.infrastructure.oa.persistence.OaFormTemplateCategoryPO;
import org.flowengine.community.infrastructure.oa.persistence.OaFormTemplatePO;
import org.flowengine.common.core.exception.ServiceException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * OA表单模板服务实现（Infrastructure Domain Service）
 *
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class OaFormTemplateDomainServiceImpl implements OaFormTemplateDomainService {

    private final OaFormTemplateMapper templateMapper;
    private final OaFormTemplateCategoryMapper categoryMapper;

    @Override
    @SuppressWarnings("unchecked")
    public PageResult<Object> findPublicTemplatePage(String keyword, String categoryId, String templateType, int pageNo, int pageSize) {
        long start = System.currentTimeMillis();
        Page<OaFormTemplatePO> page = new Page<>(pageNo, pageSize);
        LambdaQueryWrapper<OaFormTemplatePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(OaFormTemplatePO::getDelFlag, "0")
                .eq(OaFormTemplatePO::getIsPublic, "1")
                .eq(OaFormTemplatePO::getPublishStatus, "1")
                .like(keyword != null, OaFormTemplatePO::getTemplateName, keyword)
                .eq(categoryId != null, OaFormTemplatePO::getCategoryId, categoryId)
                .eq(templateType != null, OaFormTemplatePO::getTemplateType, templateType)
                .orderByDesc(OaFormTemplatePO::getUseCount);
        IPage<OaFormTemplatePO> result = templateMapper.selectPage(page, wrapper);
        log.info("Public template page query, keyword={}, cost={}ms", keyword, System.currentTimeMillis() - start);
        return OaPageResults.from(result);
    }

    @Override
    @SuppressWarnings("unchecked")
    public List<Object> findRecommendList() {
        long start = System.currentTimeMillis();
        List<OaFormTemplatePO> list = templateMapper.selectList(
                new LambdaQueryWrapper<OaFormTemplatePO>()
                        .eq(OaFormTemplatePO::getDelFlag, "0")
                        .eq(OaFormTemplatePO::getIsPublic, "1")
                        .eq(OaFormTemplatePO::getIsRecommend, "1")
                        .eq(OaFormTemplatePO::getPublishStatus, "1")
                        .orderByDesc(OaFormTemplatePO::getUseCount)
                        .last("LIMIT 10")
        );
        log.info("Recommend template list, count={}, cost={}ms", list.size(), System.currentTimeMillis() - start);
        return (List<Object>) (List<?>) list;
    }

    @Override
    @SuppressWarnings("unchecked")
    public PageResult<Object> findMyTemplatePage(String userId, String keyword, String templateType, int pageNo, int pageSize) {
        long start = System.currentTimeMillis();
        Page<OaFormTemplatePO> page = new Page<>(pageNo, pageSize);
        LambdaQueryWrapper<OaFormTemplatePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(OaFormTemplatePO::getDelFlag, "0")
                .eq(OaFormTemplatePO::getCreateBy, userId)
                .like(keyword != null, OaFormTemplatePO::getTemplateName, keyword)
                .eq(templateType != null, OaFormTemplatePO::getTemplateType, templateType)
                .orderByDesc(OaFormTemplatePO::getCreateTime);
        IPage<OaFormTemplatePO> result = templateMapper.selectPage(page, wrapper);
        log.info("My template page query, userId={}, cost={}ms", userId, System.currentTimeMillis() - start);
        return OaPageResults.from(result);
    }

    @Override
    public Object findTemplateDetail(String id) {
        return templateMapper.selectById(id);
    }

    @Override
    @Transactional
    public String createTemplate(Map<String, Object> data, String userId) {
        OaFormTemplatePO template = new OaFormTemplatePO();
        template.setId(UUID.randomUUID().toString());
        template.setTemplateName((String) data.get("templateName"));
        template.setTemplateCode("TPL" + System.currentTimeMillis());
        template.setCategoryId((String) data.get("categoryId"));
        template.setCategoryName((String) data.get("categoryName"));
        template.setTemplateType((String) data.get("templateType"));
        template.setDescription((String) data.get("description"));
        template.setContent((String) data.get("content"));
        template.setCoverUrl((String) data.get("coverUrl"));
        template.setUseCount(0);
        template.setPublishStatus((String) data.getOrDefault("publishStatus", "0"));
        template.setIsPublic((String) data.getOrDefault("isPublic", "0"));
        template.setIsRecommend((String) data.getOrDefault("isRecommend", "0"));
        template.setCreateBy(userId);
        template.setCreateTime(LocalDateTime.now());
        template.setUpdateBy(userId);
        template.setUpdateTime(LocalDateTime.now());
        template.setDelFlag("0");

        templateMapper.insert(template);
        log.info("Template created id={}", template.getId());
        return template.getId();
    }

    @Override
    @Transactional
    public void updateTemplate(String id, Map<String, Object> data, String userId) {
        OaFormTemplatePO existing = templateMapper.selectById(id);
        if (existing == null) throw new ServiceException("模板不存在");

        if (data.containsKey("templateName")) existing.setTemplateName((String) data.get("templateName"));
        if (data.containsKey("categoryId")) existing.setCategoryId((String) data.get("categoryId"));
        if (data.containsKey("categoryName")) existing.setCategoryName((String) data.get("categoryName"));
        if (data.containsKey("templateType")) existing.setTemplateType((String) data.get("templateType"));
        if (data.containsKey("description")) existing.setDescription((String) data.get("description"));
        if (data.containsKey("content")) existing.setContent((String) data.get("content"));
        if (data.containsKey("coverUrl")) existing.setCoverUrl((String) data.get("coverUrl"));
        if (data.containsKey("isPublic")) existing.setIsPublic((String) data.get("isPublic"));
        if (data.containsKey("publishStatus")) existing.setPublishStatus((String) data.get("publishStatus"));
        if (data.containsKey("sort")) existing.setSort((Integer) data.get("sort"));

        existing.setUpdateBy(userId);
        existing.setUpdateTime(LocalDateTime.now());
        templateMapper.updateById(existing);
        log.info("Template updated id={}", id);
    }

    @Override
    @Transactional
    public void publishTemplate(String id, String userId) {
        OaFormTemplatePO existing = templateMapper.selectById(id);
        if (existing == null) throw new ServiceException("模板不存在");
        existing.setPublishStatus("1");
        existing.setUpdateBy(userId);
        existing.setUpdateTime(LocalDateTime.now());
        templateMapper.updateById(existing);
        log.info("Template published id={}", id);
    }

    @Override
    @Transactional
    public void deleteTemplate(String id, String userId) {
        OaFormTemplatePO existing = templateMapper.selectById(id);
        if (existing == null) throw new ServiceException("模板不存在");
        existing.setDelFlag("1");
        existing.setUpdateBy(userId);
        existing.setUpdateTime(LocalDateTime.now());
        templateMapper.updateById(existing);
        log.info("Template deleted id={}", id);
    }

    @Override
    @Transactional
    public void useTemplate(String id) {
        OaFormTemplatePO template = templateMapper.selectById(id);
        if (template == null) throw new ServiceException("模板不存在");
        template.setUseCount((template.getUseCount() != null ? template.getUseCount() : 0) + 1);
        templateMapper.updateById(template);
    }

    @Override
    @SuppressWarnings("unchecked")
    public List<Object> findCategoryList() {
        long start = System.currentTimeMillis();
        List<OaFormTemplateCategoryPO> list = categoryMapper.selectList(
                new LambdaQueryWrapper<OaFormTemplateCategoryPO>()
                        .eq(OaFormTemplateCategoryPO::getDelFlag, "0")
                        .orderByAsc(OaFormTemplateCategoryPO::getSort)
        );
        log.info("Form template category list, count={}, cost={}ms", list.size(), System.currentTimeMillis() - start);
        return (List<Object>) (List<?>) list;
    }

    @Override
    @Transactional
    public String createCategory(Map<String, Object> data, String userId) {
        OaFormTemplateCategoryPO category = new OaFormTemplateCategoryPO();
        category.setId(UUID.randomUUID().toString());
        category.setCategoryName((String) data.get("categoryName"));
        category.setParentId((String) data.get("parentId"));
        category.setIcon((String) data.get("icon"));
        category.setSort((Integer) data.get("sort"));
        category.setStatus((String) data.getOrDefault("status", "1"));
        category.setCreateBy(userId);
        category.setCreateTime(LocalDateTime.now());
        category.setUpdateBy(userId);
        category.setUpdateTime(LocalDateTime.now());
        category.setDelFlag("0");

        categoryMapper.insert(category);
        log.info("Form template category created id={}", category.getId());
        return category.getId();
    }

    @Override
    @Transactional
    public void updateCategory(String id, Map<String, Object> data, String userId) {
        OaFormTemplateCategoryPO existing = categoryMapper.selectById(id);
        if (existing == null) throw new ServiceException("分类不存在");

        if (data.containsKey("categoryName")) existing.setCategoryName((String) data.get("categoryName"));
        if (data.containsKey("parentId")) existing.setParentId((String) data.get("parentId"));
        if (data.containsKey("icon")) existing.setIcon((String) data.get("icon"));
        if (data.containsKey("sort")) existing.setSort((Integer) data.get("sort"));
        if (data.containsKey("status")) existing.setStatus((String) data.get("status"));

        existing.setUpdateBy(userId);
        existing.setUpdateTime(LocalDateTime.now());
        categoryMapper.updateById(existing);
        log.info("Form template category updated id={}", id);
    }

    @Override
    @Transactional
    public void deleteCategory(String id, String userId) {
        OaFormTemplateCategoryPO existing = categoryMapper.selectById(id);
        if (existing == null) throw new ServiceException("分类不存在");
        existing.setDelFlag("1");
        existing.setUpdateBy(userId);
        existing.setUpdateTime(LocalDateTime.now());
        categoryMapper.updateById(existing);
        log.info("Form template category deleted id={}", id);
    }
}
