package org.flowengine.wiki.application.wiki.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.wiki.application.wiki.dto.WikiCategoryCreateDTO;
import org.flowengine.wiki.application.wiki.dto.WikiCategoryUpdateDTO;
import org.flowengine.wiki.application.wiki.service.WikiCategoryService;
import org.flowengine.wiki.domain.model.wiki.entity.WikiCategory;
import org.flowengine.wiki.domain.model.wiki.repository.WikiCategoryRepository;
import org.flowengine.wiki.infrastructure.wiki.cache.WikiCacheService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 词条分类应用服务实现
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class WikiCategoryServiceImpl implements WikiCategoryService {

    private final WikiCategoryRepository categoryRepository;
    private final WikiCacheService cacheService;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createCategory(WikiCategoryCreateDTO dto) {
        WikiCategory category = new WikiCategory();
        category.setCategoryName(dto.getCategoryName());
        category.setCategoryCode(dto.getCategoryCode());
        category.setIcon(dto.getIcon());
        category.setParentId(dto.getParentId() != null ? dto.getParentId() : 0L);
        category.setSort(dto.getSort() != null ? dto.getSort() : 0);
        category.setDescription(dto.getDescription());
        category.setEntryCount(0);
        category.setStatus(WikiCategory.STATUS_ENABLED);
        category.setDelFlag("0");
        category.setCreateTime(LocalDateTime.now());
        category.setUpdateTime(LocalDateTime.now());

        WikiCategory saved = categoryRepository.save(category);
        log.info("创建分类成功: id={}, name={}", saved.getId(), dto.getCategoryName());
        return saved.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateCategory(WikiCategoryUpdateDTO dto) {
        Optional<WikiCategory> optional = categoryRepository.findById(dto.getId());
        if (optional.isEmpty()) {
            log.warn("更新分类失败，分类不存在: id={}", dto.getId());
            return false;
        }

        WikiCategory category = optional.get();

        if (dto.getCategoryName() != null) {
            category.setCategoryName(dto.getCategoryName());
        }
        if (dto.getIcon() != null) {
            category.setIcon(dto.getIcon());
        }
        if (dto.getSort() != null) {
            category.setSort(dto.getSort());
        }
        if (dto.getDescription() != null) {
            category.setDescription(dto.getDescription());
        }
        if (dto.getStatus() != null) {
            category.setStatus(dto.getStatus());
        }

        category.setUpdateTime(LocalDateTime.now());
        categoryRepository.save(category);
        cacheService.evictArticle(dto.getId());
        log.info("更新分类成功: id={}", dto.getId());
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteCategory(Long id) {
        Optional<WikiCategory> optional = categoryRepository.findById(id);
        if (optional.isEmpty()) {
            return false;
        }

        WikiCategory category = optional.get();
        category.setDelFlag("1");
        category.setUpdateTime(LocalDateTime.now());
        categoryRepository.save(category);

        log.info("删除分类成功: id={}", id);
        return true;
    }

    @Override
    public Map<String, Object> getCategoryDetail(Long id) {
        Map<String, Object> cached = cacheService.getCachedCategory(id);
        if (cached != null) {
            return cached;
        }

        Optional<WikiCategory> optional = categoryRepository.findById(id);
        if (optional.isEmpty()) {
            return Collections.emptyMap();
        }

        WikiCategory category = optional.get();
        Map<String, Object> result = convertToMap(category);
        cacheService.cacheCategory(id, result);
        return result;
    }

    @Override
    public List<Map<String, Object>> getAllCategories() {
        List<WikiCategory> categories = categoryRepository.findAllEnabled();
        return categories.stream()
            .map(this::convertToMap)
            .collect(Collectors.toList());
    }

    @Override
    public List<Map<String, Object>> getCategoryTree() {
        List<WikiCategory> allCategories = categoryRepository.findAllEnabled();
        List<WikiCategory> rootCategories = allCategories.stream()
            .filter(c -> c.getParentId() == null || c.getParentId() == 0L)
            .collect(Collectors.toList());

        return buildTree(rootCategories, allCategories);
    }

    @Override
    public List<Map<String, Object>> getHotCategories(int limit) {
        List<WikiCategory> categories = categoryRepository.findHotCategories(limit);
        return categories.stream()
            .map(this::convertToMap)
            .collect(Collectors.toList());
    }

    private List<Map<String, Object>> buildTree(List<WikiCategory> roots, List<WikiCategory> all) {
        return roots.stream().map(root -> {
            Map<String, Object> node = convertToMap(root);
            List<WikiCategory> children = all.stream()
                .filter(c -> root.getId().equals(c.getParentId()))
                .collect(Collectors.toList());
            if (!children.isEmpty()) {
                node.put("children", buildTree(children, all));
            }
            return node;
        }).collect(Collectors.toList());
    }

    private Map<String, Object> convertToMap(WikiCategory category) {
        Map<String, Object> map = new HashMap<>();
        map.put("id", category.getId());
        map.put("categoryName", category.getCategoryName());
        map.put("categoryCode", category.getCategoryCode());
        map.put("icon", category.getIcon());
        map.put("parentId", category.getParentId());
        map.put("sort", category.getSort());
        map.put("description", category.getDescription());
        map.put("entryCount", category.getEntryCount());
        map.put("status", category.getStatus());
        map.put("createTime", category.getCreateTime());
        map.put("updateTime", category.getUpdateTime());
        return map;
    }
}
