package org.flowengine.market.application.category.service;

import org.flowengine.market.application.common.vo.MarketCategoryVO;

import java.util.List;

/**
 * 市场分类服务接口
 *
 * @author 陈伟华
 * @since JDK 25
 */
public interface MarketCategoryService {

    /**
     * 获取分类列表（按模块）
     *
     * @param module 模块标识
     * @return 分类列表
     */
    List<MarketCategoryVO> getCategoryList(String module);

    /**
     * 获取所有分类
     *
     * @return 所有分类列表
     */
    List<MarketCategoryVO> getAllCategories();
}