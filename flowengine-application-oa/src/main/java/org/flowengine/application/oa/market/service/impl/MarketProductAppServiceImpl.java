package org.flowengine.application.oa.market.service.impl;

import org.flowengine.domain.po.oaproject.market.FeMarketProductPO;
import org.flowengine.domain.po.oaproject.market.FeMarketProductCategoryPO;
import org.flowengine.domain.repository.oaproject.market.MarketProductRepository;
import org.flowengine.application.oa.market.dto.*;
import org.flowengine.application.oa.market.service.MarketProductAppService;
import org.flowengine.common.core.exception.ServiceException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 市场产品应用服务实现
 *
 * @author 陈伟华
 */
@Service
public class MarketProductAppServiceImpl implements MarketProductAppService {

    private static final Logger log = LoggerFactory.getLogger(MarketProductAppServiceImpl.class);
    private final MarketProductRepository productRepository;

    public MarketProductAppServiceImpl(MarketProductRepository productRepository) {
        this.productRepository = productRepository;
    }

    @Override
    public ProductListResp listProducts(ProductQueryDTO query) {
        log.info("查询产品列表: pageNo={}, pageSize={}, productName={}, categoryId={}",
                query.getPageNo(), query.getPageSize(), query.getProductName(), query.getCategoryId());

        ProductListResp resp = new ProductListResp();
        resp.setPageNo(query.getPageNo());
        resp.setPageSize(query.getPageSize());

        List<FeMarketProductPO> poList = productRepository.selectList();
        List<FeMarketProductPO> filtered = poList.stream()
                .filter(p -> query.getProductName() == null || p.getProductName().contains(query.getProductName()))
                .filter(p -> query.getCategoryId() == null || (p.getCategoryId() != null && p.getCategoryId().equals(query.getCategoryId())))
                .filter(p -> query.getStatus() == null || (p.getStatus() != null && p.getStatus().equals(query.getStatus())))
                .collect(Collectors.toList());

        long total = filtered.size();
        int fromIndex = (query.getPageNo() - 1) * query.getPageSize();
        int toIndex = Math.min(fromIndex + query.getPageSize(), filtered.size());
        List<FeMarketProductPO> pageList = fromIndex < filtered.size() ? filtered.subList(fromIndex, toIndex) : new ArrayList<>();

        resp.setTotal(total);
        resp.setList(convertProductList(pageList));
        return resp;
    }

    @Override
    public ProductVO getProductDetail(Long id) {
        log.info("获取产品详情: id={}", id);
        FeMarketProductPO po = productRepository.selectById(id);
        if (po == null) {
            log.warn("产品不存在: id={}", id);
            return null;
        }
        return convertProductVO(po);
    }

    @Override
    public Long createOrUpdateProduct(ProductCreateDTO dto, Long userId, String userName) {
        log.info("创建/更新产品: productName={}, userId={}", dto.getProductName(), userId);

        FeMarketProductPO po;
        if (dto.getProductId() != null) {
            po = productRepository.selectById(dto.getProductId());
            if (po == null) {
                log.error("产品不存在: id={}", dto.getProductId());
                throw new ServiceException("产品不存在");
            }
        } else {
            po = new FeMarketProductPO();
        }

        po.setProductName(dto.getProductName());
        po.setCategoryId(dto.getCategoryId());
        po.setPrice(dto.getPrice());
        po.setDescription(dto.getDescription());
        po.setStatus(dto.getStatus() != null ? dto.getStatus() : "0");

        if (dto.getProductId() != null) {
            productRepository.updateById(po);
            return dto.getProductId();
        } else {
            productRepository.insert(po);
            return po.getProductId();
        }
    }

    @Override
    public void deleteProduct(Long id) {
        log.info("删除产品: id={}", id);
        productRepository.deleteById(id);
    }

    @Override
    public String copyProduct(Long id, Long userId, String userName) {
        log.info("复制产品: id={}, userId={}", id, userId);

        FeMarketProductPO original = productRepository.selectById(id);
        if (original == null) {
            log.error("产品不存在: id={}", id);
            throw new ServiceException("产品不存在");
        }

        FeMarketProductPO copy = new FeMarketProductPO();
        copy.setProductName(original.getProductName() + "(副本)");
        copy.setCategoryId(original.getCategoryId());
        copy.setPrice(original.getPrice());
        copy.setDescription(original.getDescription());
        copy.setStatus("0");

        productRepository.insert(copy);
        return String.valueOf(copy.getProductId());
    }

    @Override
    public void onlineProduct(Long id, Long userId, String userName) {
        log.info("上线产品: id={}, userId={}", id, userId);
        FeMarketProductPO po = productRepository.selectById(id);
        if (po == null) {
            log.error("产品不存在: id={}", id);
            throw new ServiceException("产品不存在");
        }
        po.setStatus("1");
        productRepository.updateById(po);
    }

    @Override
    public void offlineProduct(Long id, Long userId, String userName) {
        log.info("下线产品: id={}, userId={}", id, userId);
        FeMarketProductPO po = productRepository.selectById(id);
        if (po == null) {
            log.error("产品不存在: id={}", id);
            throw new ServiceException("产品不存在");
        }
        po.setStatus("0");
        productRepository.updateById(po);
    }

    @Override
    public ProductCategoryListResp listCategories() {
        log.info("查询产品分类列表");
        ProductCategoryListResp resp = new ProductCategoryListResp();
        List<FeMarketProductCategoryPO> poList = productRepository.selectCategoryList();
        resp.setList(convertCategoryList(poList));
        return resp;
    }

    @Override
    public Long createOrUpdateCategory(ProductCategoryCreateDTO dto, Long userId, String userName) {
        log.info("创建/更新产品分类: categoryName={}, userId={}", dto.getCategoryName(), userId);

        FeMarketProductCategoryPO po;
        if (dto.getCategoryId() != null) {
            po = productRepository.selectCategoryById(dto.getCategoryId());
            if (po == null) {
                log.error("产品分类不存在: id={}", dto.getCategoryId());
                throw new ServiceException("产品分类不存在");
            }
        } else {
            po = new FeMarketProductCategoryPO();
        }

        po.setCategoryName(dto.getCategoryName());
        po.setParentId(dto.getParentId());
        po.setSortOrder(dto.getSortOrder() != null ? dto.getSortOrder() : 0);

        if (dto.getCategoryId() != null) {
            productRepository.updateCategoryById(po);
            return dto.getCategoryId();
        } else {
            productRepository.insertCategory(po);
            return po.getCategoryId();
        }
    }

    @Override
    public void deleteCategory(Long id) {
        log.info("删除产品分类: id={}", id);
        productRepository.deleteCategoryById(id);
    }

    private List<ProductVO> convertProductList(List<FeMarketProductPO> poList) {
        if (poList == null || poList.isEmpty()) {
            return new ArrayList<>();
        }
        return poList.stream().map(this::convertProductVO).collect(Collectors.toList());
    }

    private ProductVO convertProductVO(FeMarketProductPO po) {
        if (po == null) {
            return null;
        }
        ProductVO vo = new ProductVO();
        vo.setProductId(po.getProductId());
        vo.setProductName(po.getProductName());
        vo.setCategoryId(po.getCategoryId());
        vo.setPrice(po.getPrice());
        vo.setDescription(po.getDescription());
        vo.setStatus(po.getStatus());
        return vo;
    }

    private List<ProductCategoryVO> convertCategoryList(List<FeMarketProductCategoryPO> poList) {
        if (poList == null || poList.isEmpty()) {
            return new ArrayList<>();
        }
        return poList.stream().map(this::convertCategoryVO).collect(Collectors.toList());
    }

    private ProductCategoryVO convertCategoryVO(FeMarketProductCategoryPO po) {
        if (po == null) {
            return null;
        }
        ProductCategoryVO vo = new ProductCategoryVO();
        vo.setCategoryId(po.getCategoryId());
        vo.setCategoryName(po.getCategoryName());
        vo.setParentId(po.getParentId());
        vo.setSortOrder(po.getSortOrder());
        return vo;
    }
}
