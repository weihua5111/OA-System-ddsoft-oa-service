package org.flowengine.wiki.application.wiki.service;

import org.flowengine.wiki.application.wiki.dto.WikiCategoryCreateDTO;
import org.flowengine.wiki.application.wiki.dto.WikiCategoryUpdateDTO;

import java.util.List;
import java.util.Map;

/**
 * 词条分类应用服务接口
 */
public interface WikiCategoryService {

    /**
     * 创建分类
     */
    Long createCategory(WikiCategoryCreateDTO dto);

    /**
     * 更新分类
     */
    boolean updateCategory(WikiCategoryUpdateDTO dto);

    /**
     * 删除分类
     */
    boolean deleteCategory(Long id);

    /**
     * 获取分类详情
     */
    Map<String, Object> getCategoryDetail(Long id);

    /**
     * 获取所有启用的分类
     */
    List<Map<String, Object>> getAllCategories();

    /**
     * 获取分类树
     */
    List<Map<String, Object>> getCategoryTree();

    /**
     * 获取热门分类
     */
    List<Map<String, Object>> getHotCategories(int limit);
}
