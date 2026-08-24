package org.flowengine.admin.application.market.service;

import org.flowengine.admin.application.market.dto.*;
import org.flowengine.admin.application.market.vo.*;
import org.flowengine.admin.domain.model.market.entity.ProductCategoryEntity;
import org.flowengine.admin.domain.model.market.entity.ProductEntity;
import org.flowengine.common.result.PageResult;

import java.util.List;

/**
 * 产品管理服务接口
 *
 * @author ChenWeihua
 */
public interface IProductService {

    PageResult<ProductEntity> page(ProductPageDTO dto);

    ProductDetailVO getById(Long id);

    Long create(ProductCreateDTO dto);

    boolean update(ProductUpdateDTO dto);

    boolean delete(Long id);

    Long copy(Long id);

    boolean updateStatus(Long id, String status);

    List<ProductCategoryTreeVO> getCategoryTree();

    Long createCategory(ProductCategoryCreateDTO dto);

    boolean updateCategory(ProductCategoryUpdateDTO dto);

    boolean deleteCategory(Long id);

    List<ProductEntity> listByCategoryId(Long categoryId);
}