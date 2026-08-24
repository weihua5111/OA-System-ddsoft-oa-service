package org.flowengine.form.application.formmarket.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.security.SecurityContext;
import org.flowengine.form.application.formmarket.dto.FormTemplateCreateDTO;
import org.flowengine.form.application.formmarket.dto.FormTemplateDetailVO;
import org.flowengine.form.application.formmarket.dto.FormTemplateQueryDTO;
import org.flowengine.form.application.formmarket.dto.FormTemplateUpdateDTO;
import org.flowengine.form.application.formmarket.dto.FormTemplateVO;
import org.flowengine.form.application.formmarket.dto.TemplateCategoryVO;
import org.flowengine.form.application.formmarket.service.IFormTemplateAppService;
import org.flowengine.form.domain.model.aggregate.FormTemplate;
import org.flowengine.form.domain.model.aggregate.FormTemplateFavorite;
import org.flowengine.form.domain.model.aggregate.OnlineForm;
import org.flowengine.form.domain.model.aggregate.TemplateCategory;
import org.flowengine.form.infrastructure.mapper.FormTemplateFavoriteMapper;
import org.flowengine.form.infrastructure.mapper.FormTemplateMapper;
import org.flowengine.form.infrastructure.mapper.OnlineFormMapper;
import org.flowengine.form.infrastructure.mapper.TemplateCategoryMapper;
import org.flowengine.common.core.exception.ServiceException;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * 表单模板应用服务实现。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class FormTemplateAppServiceImpl implements IFormTemplateAppService {

    private final FormTemplateMapper templateMapper;
    private final FormTemplateFavoriteMapper favoriteMapper;
    private final TemplateCategoryMapper categoryMapper;
    private final OnlineFormMapper onlineFormMapper;

    @Override
    public Page<FormTemplateVO> getTemplatePage(FormTemplateQueryDTO query) {
        Page<FormTemplate> page = new Page<>(query.getPageNum(), query.getPageSize());
        LambdaQueryWrapper<FormTemplate> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FormTemplate::getStatus, "active")
            .orderByDesc(FormTemplate::getUpdateTime);

        if (query.getCategoryId() != null) {
            wrapper.eq(FormTemplate::getCategoryId, query.getCategoryId());
        }
        if (query.getKeyword() != null && !query.getKeyword().isEmpty()) {
            wrapper.and(w -> w.like(FormTemplate::getName, query.getKeyword())
                .or()
                .like(FormTemplate::getDescription, query.getKeyword()));
        }

        Page<FormTemplate> result = templateMapper.selectPage(page, wrapper);
        Page<FormTemplateVO> voPage = new Page<>();
        BeanUtils.copyProperties(result, voPage);
        voPage.setRecords(result.getRecords().stream()
            .map(this::convertToVO)
            .collect(Collectors.toList()));
        return voPage;
    }

    @Override
    public FormTemplateDetailVO getTemplateDetail(String id) {
        FormTemplate template = templateMapper.selectById(id);
        if (template == null) {
            throw new ServiceException("模板不存在");
        }

        FormTemplateDetailVO vo = new FormTemplateDetailVO();
        BeanUtils.copyProperties(template, vo);
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String createTemplate(FormTemplateCreateDTO dto) {
        FormTemplate template = new FormTemplate();
        BeanUtils.copyProperties(dto, template);
        template.setId(generateId());
        template.setStatus("active");
        template.setPublishStatus("private");
        template.setCreateBy(SecurityContext.getCurrentUsername());
        template.setCreateTime(LocalDateTime.now());
        template.setUpdateTime(LocalDateTime.now());
        template.setUseCount(0);
        template.setFavoriteCount(0);

        templateMapper.insert(template);
        return template.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateTemplate(String id, FormTemplateUpdateDTO dto) {
        FormTemplate template = templateMapper.selectById(id);
        if (template == null) {
            throw new ServiceException("模板不存在");
        }

        BeanUtils.copyProperties(dto, template);
        template.setUpdateTime(LocalDateTime.now());
        templateMapper.updateById(template);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteTemplate(String id) {
        FormTemplate template = templateMapper.selectById(id);
        if (template == null) {
            throw new ServiceException("模板不存在");
        }

        template.setStatus("deleted");
        templateMapper.updateById(template);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void publishTemplate(String id) {
        FormTemplate template = templateMapper.selectById(id);
        if (template == null) {
            throw new ServiceException("模板不存在");
        }

        template.setPublishStatus("public");
        template.setPublishTime(LocalDateTime.now());
        template.setUpdateTime(LocalDateTime.now());
        templateMapper.updateById(template);
    }

    @Override
    public Page<FormTemplateVO> getMyTemplatePage(FormTemplateQueryDTO query) {
        Page<FormTemplate> page = new Page<>(query.getPageNum(), query.getPageSize());
        LambdaQueryWrapper<FormTemplate> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FormTemplate::getCreateBy, SecurityContext.getCurrentUsername())
            .ne(FormTemplate::getStatus, "deleted")
            .orderByDesc(FormTemplate::getUpdateTime);

        Page<FormTemplate> result = templateMapper.selectPage(page, wrapper);
        Page<FormTemplateVO> voPage = new Page<>();
        BeanUtils.copyProperties(result, voPage);
        voPage.setRecords(result.getRecords().stream()
            .map(this::convertToVO)
            .collect(Collectors.toList()));
        return voPage;
    }

    @Override
    public Page<FormTemplateVO> getPublicTemplatePage(FormTemplateQueryDTO query) {
        Page<FormTemplate> page = new Page<>(query.getPageNum(), query.getPageSize());
        LambdaQueryWrapper<FormTemplate> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FormTemplate::getPublishStatus, "public")
            .eq(FormTemplate::getStatus, "active")
            .orderByDesc(FormTemplate::getUseCount);

        if (query.getCategoryId() != null) {
            wrapper.eq(FormTemplate::getCategoryId, query.getCategoryId());
        }

        Page<FormTemplate> result = templateMapper.selectPage(page, wrapper);
        Page<FormTemplateVO> voPage = new Page<>();
        BeanUtils.copyProperties(result, voPage);
        voPage.setRecords(result.getRecords().stream()
            .map(this::convertToVO)
            .collect(Collectors.toList()));
        return voPage;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void favoriteTemplate(String id) {
        Long userId = SecurityContext.getCurrentUserId();
        if (userId == null) {
            throw new ServiceException("请先登录");
        }

        LambdaQueryWrapper<FormTemplateFavorite> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FormTemplateFavorite::getTemplateId, id)
            .eq(FormTemplateFavorite::getUserId, userId);
        FormTemplateFavorite existing = favoriteMapper.selectOne(wrapper);

        if (existing == null) {
            FormTemplateFavorite favorite = new FormTemplateFavorite();
            favorite.setId(generateId());
            favorite.setTemplateId(id);
            favorite.setUserId(userId);
            favorite.setCreateTime(LocalDateTime.now());
            favoriteMapper.insert(favorite);

            FormTemplate template = templateMapper.selectById(id);
            if (template != null) {
                template.setFavoriteCount(template.getFavoriteCount() + 1);
                templateMapper.updateById(template);
            }
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void unfavoriteTemplate(String id) {
        Long userId = SecurityContext.getCurrentUserId();
        if (userId == null) {
            throw new ServiceException("请先登录");
        }

        favoriteMapper.delete(new LambdaQueryWrapper<FormTemplateFavorite>()
            .eq(FormTemplateFavorite::getId, id)
            .eq(FormTemplateFavorite::getUserId, userId));
    }

    @Override
    public Page<FormTemplateVO> getFavoriteTemplatePage(FormTemplateQueryDTO query) {
        Long userId = SecurityContext.getCurrentUserId();
        if (userId == null) {
            return new Page<>();
        }

        List<FormTemplateFavorite> favorites = favoriteMapper.selectList(
            new LambdaQueryWrapper<FormTemplateFavorite>()
                .eq(FormTemplateFavorite::getUserId, userId)
                .orderByDesc(FormTemplateFavorite::getCreateTime));

        List<FormTemplateVO> voList = favorites.stream()
            .map(favorite -> {
                FormTemplate template = templateMapper.selectById(favorite.getTemplateId());
                if (template == null) {
                    return null;
                }
                FormTemplateVO vo = convertToVO(template);
                vo.setIsFavorited(true);
                return vo;
            })
            .filter(vo -> vo != null)
            .collect(Collectors.toList());

        Page<FormTemplateVO> voPage = new Page<>();
        voPage.setTotal(voList.size());
        int fromIndex = (int) ((query.getPageNum() - 1) * query.getPageSize().intValue());
        int toIndex = Math.min(fromIndex + query.getPageSize().intValue(), voList.size());
        voPage.setRecords(fromIndex < voList.size() ? voList.subList(fromIndex, toIndex) : new ArrayList<>());
        return voPage;
    }

    @Override
    public List<TemplateCategoryVO> getCategoryList() {
        List<TemplateCategory> categories = categoryMapper.selectList(
            new LambdaQueryWrapper<TemplateCategory>()
                .orderByAsc(TemplateCategory::getSort)
                .orderByAsc(TemplateCategory::getCreateTime));

        return categories.stream()
            .map(category -> {
                TemplateCategoryVO vo = new TemplateCategoryVO();
                BeanUtils.copyProperties(category, vo);
                return vo;
            })
            .collect(Collectors.toList());
    }

    @Override
    public String useTemplate(String id) {
        FormTemplate template = templateMapper.selectById(id);
        if (template == null) {
            throw new ServiceException("模板不存在");
        }

        FormTemplate newTemplate = new FormTemplate();
        BeanUtils.copyProperties(template, newTemplate);
        newTemplate.setId(generateId());
        newTemplate.setName(template.getName() + " (副本)");
        newTemplate.setCreateBy(SecurityContext.getCurrentUsername());
        newTemplate.setCreateTime(LocalDateTime.now());
        newTemplate.setUpdateTime(LocalDateTime.now());
        newTemplate.setPublishStatus("private");
        newTemplate.setUseCount(0);
        newTemplate.setFavoriteCount(0);

        templateMapper.insert(newTemplate);
        return newTemplate.getId();
    }

    @Override
    public List<FormTemplateVO> getRecommendTemplates(Integer limit) {
        LambdaQueryWrapper<FormTemplate> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FormTemplate::getPublishStatus, "public")
            .eq(FormTemplate::getStatus, "active")
            .orderByDesc(FormTemplate::getUseCount)
            .last("LIMIT " + limit);

        return templateMapper.selectList(wrapper).stream()
            .map(this::convertToVO)
            .collect(Collectors.toList());
    }

    @Override
    public String copyTemplate(String id) {
        FormTemplate original = templateMapper.selectById(id);
        if (original == null) {
            throw new ServiceException("模板不存在");
        }

        FormTemplate copy = new FormTemplate();
        BeanUtils.copyProperties(original, copy);
        copy.setId(generateId());
        copy.setName(original.getName() + "_副本");
        copy.setCreateBy(SecurityContext.getCurrentUsername());
        copy.setCreateTime(LocalDateTime.now());
        copy.setUpdateTime(LocalDateTime.now());
        copy.setUseCount(0);
        copy.setFavoriteCount(0);
        copy.setPublishStatus("private");

        templateMapper.insert(copy);
        return copy.getId();
    }

    private FormTemplateVO convertToVO(FormTemplate template) {
        FormTemplateVO vo = new FormTemplateVO();
        BeanUtils.copyProperties(template, vo);
        return vo;
    }

    private String generateId() {
        return UUID.randomUUID().toString().replace("-", "");
    }
}
