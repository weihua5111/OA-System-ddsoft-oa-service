package org.flowengine.wiki.application.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.wiki.application.dto.CategoryCmd;
import org.flowengine.wiki.application.dto.CategoryNodeVO;
import org.flowengine.wiki.application.support.WikiIdText;
import org.flowengine.wiki.domain.entity.WikiCategory;
import org.flowengine.wiki.domain.repository.ArticleRepository;
import org.flowengine.wiki.domain.repository.CategoryRepository;
import org.flowengine.wiki.domain.repository.SpaceRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 目录应用服务。
 * 20261127-chenweihua：一个空间一次取全量目录、内存组树（百级节点，避免递归 SQL）；
 * 移动目录（改 parentId）必须做环路校验，否则父子互相指会让树渲染死循环。
 */
@Service("wikiCategoryApplicationService")
@RequiredArgsConstructor
public class CategoryApplicationService {

    private final CategoryRepository categoryRepository;
    private final SpaceRepository spaceRepository;
    private final ArticleRepository articleRepository;

    private static final int NAME_MAX = 50;
    private static final long ROOT = 0L;
    private static final String NOT_DELETED = "0";
    /** 环路校验的向上遍历上限：目录层级远小于此值，超出即视为脏数据 */
    private static final int MAX_DEPTH = 32;

    /** 目录树：articleCount 为直属已发布文档数（一次聚合查回） */
    public List<CategoryNodeVO> tree(Long spaceId) {
        if (spaceId == null) {
            throw new ServiceException("空间ID不能为空");
        }
        if (spaceRepository.selectById(spaceId) == null) {
            throw new ServiceException("空间不存在或已删除");
        }
        List<WikiCategory> categories = categoryRepository.selectBySpaceId(spaceId);
        if (categories.isEmpty()) {
            return List.of();
        }
        Map<Long, Long> counts = articleRepository.countPublishedByCategoryIds(
                categories.stream().map(WikiCategory::getId).toList());
        Map<Long, CategoryNodeVO> nodes = new HashMap<>();
        for (WikiCategory c : categories) {
            CategoryNodeVO node = new CategoryNodeVO();
            node.setId(String.valueOf(c.getId()));
            node.setSpaceId(String.valueOf(c.getSpaceId()));
            node.setParentId(String.valueOf(c.getParentId()));
            node.setName(c.getName());
            node.setSort(c.getSort());
            node.setArticleCount(counts.getOrDefault(c.getId(), 0L));
            nodes.put(c.getId(), node);
        }
        List<CategoryNodeVO> roots = new ArrayList<>();
        for (WikiCategory c : categories) {
            CategoryNodeVO node = nodes.get(c.getId());
            CategoryNodeVO parent = c.getParentId() == null ? null : nodes.get(c.getParentId());
            // 父节点缺失（被并发删除）时按一级目录处理，避免整枝在页面上消失
            if (parent == null) {
                roots.add(node);
            } else {
                parent.getChildren().add(node);
            }
        }
        return roots;
    }

    @Transactional(rollbackFor = Exception.class)
    public Long create(CategoryCmd cmd, Long userId) {
        if (cmd == null) {
            throw new ServiceException("目录信息不能为空");
        }
        Long spaceId = WikiIdText.require(cmd.getSpaceId(), "空间ID");
        if (spaceRepository.selectById(spaceId) == null) {
            throw new ServiceException("空间不存在或已删除");
        }
        Long parentId = parentOrRoot(cmd.getParentId());
        if (parentId != ROOT) {
            requireInSpace(parentId, spaceId);
        }
        String name = validateName(cmd.getName());
        if (categoryRepository.existsByName(spaceId, parentId, name, null)) {
            throw new ServiceException("同级目录下已存在同名目录");
        }
        LocalDateTime now = LocalDateTime.now();
        WikiCategory category = new WikiCategory();
        category.setSpaceId(spaceId);
        category.setParentId(parentId);
        category.setName(name);
        category.setSort(cmd.getSort() == null ? 0 : cmd.getSort());
        category.setDelFlag(NOT_DELETED);
        category.setCreateBy(userId);
        category.setCreateTime(now);
        categoryRepository.insert(category);
        return category.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(Long id, CategoryCmd cmd, Long userId) {
        if (cmd == null) {
            throw new ServiceException("目录信息不能为空");
        }
        WikiCategory category = require(id);
        String name = validateName(cmd.getName());
        Long parentId = category.getParentId() == null ? ROOT : category.getParentId();
        if (StringUtils.hasText(cmd.getParentId())) {
            parentId = parentOrRoot(cmd.getParentId());
        }
        if (parentId != ROOT) {
            requireInSpace(parentId, category.getSpaceId());
            assertNoCycle(category.getId(), parentId);
        }
        if (categoryRepository.existsByName(category.getSpaceId(), parentId, name, id)) {
            throw new ServiceException("同级目录下已存在同名目录");
        }
        category.setName(name);
        category.setParentId(parentId);
        category.setSort(cmd.getSort() == null ? 0 : cmd.getSort());
        category.setUpdateBy(userId);
        categoryRepository.update(category);
    }

    /** 删除目录：有子目录或文档时拒绝（文档不能失去归属，也不做级联删除） */
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        require(id);
        if (categoryRepository.existsChild(id)) {
            throw new ServiceException("目录下还有子目录，请先删除子目录");
        }
        if (articleRepository.countByCategoryId(id) > 0) {
            throw new ServiceException("目录下还有文档，无法删除");
        }
        categoryRepository.softDeleteById(id);
    }

    /** 供文档服务复用：目录必须存在且属于指定空间 */
    public WikiCategory requireInSpace(Long categoryId, Long spaceId) {
        WikiCategory category = require(categoryId);
        if (!category.getSpaceId().equals(spaceId)) {
            throw new ServiceException("目录不属于该空间");
        }
        return category;
    }

    private WikiCategory require(Long id) {
        if (id == null) {
            throw new ServiceException("目录ID不能为空");
        }
        WikiCategory category = categoryRepository.selectById(id);
        if (category == null) {
            throw new ServiceException("目录不存在或已删除");
        }
        return category;
    }

    /**
     * 环路校验：把 parentId 挂到自己或自己的子孙下会让树成环。
     * 从目标父节点向上走到根，沿途遇到自己即拒绝。
     */
    private void assertNoCycle(Long id, Long parentId) {
        if (id.equals(parentId)) {
            throw new ServiceException("不能把目录移动到自身下");
        }
        Long cursor = parentId;
        int depth = 0;
        while (cursor != null && cursor != ROOT && depth++ < MAX_DEPTH) {
            if (cursor.equals(id)) {
                throw new ServiceException("不能把目录移动到自己的子目录下");
            }
            WikiCategory parent = categoryRepository.selectById(cursor);
            cursor = parent == null ? ROOT : parent.getParentId();
        }
    }

    private static Long parentOrRoot(String raw) {
        Long parsed = WikiIdText.parse(raw, "父目录ID");
        return parsed == null ? ROOT : parsed;
    }

    private static String validateName(String name) {
        if (!StringUtils.hasText(name)) {
            throw new ServiceException("目录名称不能为空");
        }
        String trimmed = name.trim();
        if (trimmed.length() > NAME_MAX) {
            throw new ServiceException("目录名称不能超过" + NAME_MAX + "字");
        }
        return trimmed;
    }
}
