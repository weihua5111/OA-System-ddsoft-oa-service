package org.flowengine.market.admin.service.impl;

import cn.dev33.satoken.stp.StpUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.market.admin.domain.bo.OaProductBo;
import org.flowengine.market.admin.domain.entity.OaProduct;
import org.flowengine.market.admin.domain.vo.OaProductVo;
import org.flowengine.market.admin.mapper.OaProductMapper;
import org.flowengine.market.admin.service.IOaProductService;
import org.flowengine.market.admin.service.IOaProductPriceService;
import org.flowengine.market.admin.service.IOaProductVersionService;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 产品 Service实现
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OaProductServiceImpl implements IOaProductService {

    private final OaProductMapper productMapper;
    private final IOaProductVersionService versionService;
    private final IOaProductPriceService priceService;

    @Override
    public IPage<OaProduct> queryPageList(OaProductBo bo) {
        LambdaQueryWrapper<OaProduct> wrapper = new LambdaQueryWrapper<>();
        if (bo.getProductName() != null && !bo.getProductName().isBlank()) {
            wrapper.like(OaProduct::getProductName, bo.getProductName());
        }
        if (bo.getStatus() != null) {
            wrapper.eq(OaProduct::getStatus, bo.getStatus());
        }
        if (bo.getCategoryId() != null) {
            wrapper.eq(OaProduct::getCategoryId, bo.getCategoryId());
        }
        if (bo.getColumnName() != null && !bo.getColumnName().isBlank()) {
            wrapper.eq(OaProduct::getColumnName, bo.getColumnName());
        }
        wrapper.orderByDesc(OaProduct::getCreateTime);
        Page<OaProduct> page = new Page<>(bo.getPageNum(), bo.getPageSize());
        return productMapper.selectPage(page, wrapper);
    }

    @Override
    public List<OaProduct> queryList(OaProductBo bo) {
        LambdaQueryWrapper<OaProduct> wrapper = new LambdaQueryWrapper<>();
        if (bo.getProductName() != null && !bo.getProductName().isBlank()) {
            wrapper.like(OaProduct::getProductName, bo.getProductName());
        }
        if (bo.getStatus() != null) {
            wrapper.eq(OaProduct::getStatus, bo.getStatus());
        }
        if (bo.getCategoryId() != null) {
            wrapper.eq(OaProduct::getCategoryId, bo.getCategoryId());
        }
        wrapper.orderByDesc(OaProduct::getCreateTime);
        return productMapper.selectList(wrapper);
    }

    @Override
    public OaProduct getById(String id) {
        return productMapper.selectById(id);
    }

    @Override
    public OaProductVo getFormData(String id) {
        OaProduct product = productMapper.selectById(id);
        if (product == null) {
            return null;
        }
        OaProductVo vo = new OaProductVo();
        vo.setId(product.getId());
        vo.setCompanyName(product.getCompanyName());
        vo.setColumnName(product.getColumnName());
        vo.setProductType(product.getProductType());
        vo.setIntroduceImg(product.getIntroduceImg());
        vo.setProductName(product.getProductName());
        vo.setSonType(product.getSonType());
        vo.setUrl(product.getUrl());
        vo.setDes(product.getDes());
        vo.setVersionIntroduction(product.getVersionIntroduction());
        vo.setIntroductionVersionDifferences(product.getIntroductionVersionDifferences());
        vo.setIsLogin(product.getIsLogin());
        vo.setVersion(product.getVersion());
        vo.setMenuId(product.getMenuId());
        vo.setType(product.getType());
        vo.setCustomerServiceId(product.getCustomerServiceId());
        vo.setCustomerServiceName(product.getCustomerServiceName());
        vo.setStatus(product.getStatus());
        vo.setCategoryId(product.getCategoryId());
        vo.setSort(product.getSort());
        vo.setCreateBy(product.getCreateBy());
        vo.setCreateTime(product.getCreateTime());
        vo.setUpdateBy(product.getUpdateBy());
        vo.setUpdateTime(product.getUpdateTime());
        return vo;
    }

    @Override
    public Boolean insert(OaProductBo bo) {
        OaProduct entity = new OaProduct();
        entity.setCompanyName(bo.getCompanyName());
        entity.setColumnName(bo.getColumnName());
        entity.setProductType(bo.getProductType());
        entity.setIntroduceImg(bo.getIntroduceImg());
        entity.setProductName(bo.getProductName());
        entity.setSonType(bo.getSonType());
        entity.setUrl(bo.getUrl());
        entity.setDes(bo.getDes());
        entity.setVersionIntroduction(bo.getVersionIntroduction());
        entity.setIntroductionVersionDifferences(bo.getIntroductionVersionDifferences());
        entity.setIsLogin(bo.getIsLogin());
        entity.setVersion(bo.getVersion());
        entity.setMenuId(bo.getMenuId());
        entity.setType(bo.getType());
        entity.setCustomerServiceId(bo.getCustomerServiceId());
        entity.setCustomerServiceName(bo.getCustomerServiceName());
        entity.setStatus(bo.getStatus() != null ? bo.getStatus() : 0);
        entity.setCategoryId(bo.getCategoryId());
        entity.setSort(bo.getSort() != null ? bo.getSort() : 0);
        entity.setCreateBy(getUsername());
        return productMapper.insert(entity) > 0;
    }

    @Override
    public Boolean update(OaProductBo bo) {
        OaProduct entity = productMapper.selectById(bo.getId());
        if (entity == null) {
            return false;
        }
        entity.setCompanyName(bo.getCompanyName());
        entity.setColumnName(bo.getColumnName());
        entity.setProductType(bo.getProductType());
        entity.setIntroduceImg(bo.getIntroduceImg());
        entity.setProductName(bo.getProductName());
        entity.setSonType(bo.getSonType());
        entity.setUrl(bo.getUrl());
        entity.setDes(bo.getDes());
        entity.setVersionIntroduction(bo.getVersionIntroduction());
        entity.setIntroductionVersionDifferences(bo.getIntroductionVersionDifferences());
        entity.setIsLogin(bo.getIsLogin());
        entity.setVersion(bo.getVersion());
        entity.setMenuId(bo.getMenuId());
        entity.setType(bo.getType());
        entity.setCustomerServiceId(bo.getCustomerServiceId());
        entity.setCustomerServiceName(bo.getCustomerServiceName());
        entity.setStatus(bo.getStatus());
        entity.setCategoryId(bo.getCategoryId());
        entity.setSort(bo.getSort());
        entity.setUpdateBy(getUsername());
        return productMapper.updateById(entity) > 0;
    }

    @Override
    public Boolean deleteById(String id) {
        return productMapper.deleteById(id) > 0;
    }

    @Override
    public Boolean copyById(String id) {
        OaProduct original = productMapper.selectById(id);
        if (original == null) {
            return false;
        }
        OaProduct copy = new OaProduct();
        copy.setCompanyName(original.getCompanyName());
        copy.setColumnName(original.getColumnName());
        copy.setProductType(original.getProductType());
        copy.setIntroduceImg(original.getIntroduceImg());
        copy.setProductName(original.getProductName() + "_副本");
        copy.setSonType(original.getSonType());
        copy.setUrl(original.getUrl());
        copy.setDes(original.getDes());
        copy.setVersionIntroduction(original.getVersionIntroduction());
        copy.setIntroductionVersionDifferences(original.getIntroductionVersionDifferences());
        copy.setIsLogin(original.getIsLogin());
        copy.setMenuId(original.getMenuId());
        copy.setType(original.getType());
        copy.setCustomerServiceId(original.getCustomerServiceId());
        copy.setCustomerServiceName(original.getCustomerServiceName());
        copy.setStatus(0);
        copy.setCategoryId(original.getCategoryId());
        copy.setSort(original.getSort());
        copy.setCreateBy(getUsername());
        return productMapper.insert(copy) > 0;
    }

    @Override
    public List<OaProduct> queryVersionList(String id) {
        return new ArrayList<>();
    }

    @Override
    public Map<String, Object> getStatistics() {
        Map<String, Object> result = new HashMap<>();
        // 统计产品总数
        long totalCount = productMapper.selectCount(null);
        // 统计上架产品数量 (status = 1)
        long onShelfCount = productMapper.selectCount(
            new LambdaQueryWrapper<OaProduct>().eq(OaProduct::getStatus, 1)
        );
        // 统计下架产品数量 (status = 0)
        long offShelfCount = productMapper.selectCount(
            new LambdaQueryWrapper<OaProduct>().eq(OaProduct::getStatus, 0)
        );
        result.put("total", totalCount);
        result.put("onShelf", onShelfCount);
        result.put("offShelf", offShelfCount);
        return result;
    }

    private String getUsername() {
        try {
            return StpUtil.getLoginIdAsString();
        } catch (Exception e) {
            return "system";
        }
    }
}
