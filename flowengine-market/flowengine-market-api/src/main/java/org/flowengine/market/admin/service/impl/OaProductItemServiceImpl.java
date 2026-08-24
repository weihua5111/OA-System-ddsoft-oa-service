package org.flowengine.market.admin.service.impl;

import cn.dev33.satoken.stp.StpUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.market.admin.domain.bo.OaProductItemBo;
import org.flowengine.market.admin.domain.entity.OaProductItem;
import org.flowengine.market.admin.domain.vo.OaProductItemVo;
import org.flowengine.market.admin.mapper.OaProductItemMapper;
import org.flowengine.market.admin.service.IOaProductItemService;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.List;

/**
 * 产品项 Service实现
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OaProductItemServiceImpl implements IOaProductItemService {

    private final OaProductItemMapper itemMapper;

    @Override
    public IPage<OaProductItem> queryPageList(OaProductItemBo bo) {
        LambdaQueryWrapper<OaProductItem> wrapper = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(bo.getName())) {
            wrapper.like(OaProductItem::getName, bo.getName());
        }
        if (StringUtils.hasText(bo.getCategoryId())) {
            wrapper.eq(OaProductItem::getCategoryId, bo.getCategoryId());
        }
        if (StringUtils.hasText(bo.getProductId())) {
            wrapper.eq(OaProductItem::getProductId, bo.getProductId());
        }
        if (bo.getStatus() != null) {
            wrapper.eq(OaProductItem::getStatus, bo.getStatus());
        }
        wrapper.orderByDesc(OaProductItem::getCreateTime);
        Page<OaProductItem> page = new Page<>(bo.getPageNum(), bo.getPageSize());
        return itemMapper.selectPage(page, wrapper);
    }

    @Override
    public List<OaProductItem> queryList(OaProductItemBo bo) {
        LambdaQueryWrapper<OaProductItem> wrapper = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(bo.getName())) {
            wrapper.like(OaProductItem::getName, bo.getName());
        }
        if (StringUtils.hasText(bo.getCategoryId())) {
            wrapper.eq(OaProductItem::getCategoryId, bo.getCategoryId());
        }
        if (bo.getStatus() != null) {
            wrapper.eq(OaProductItem::getStatus, bo.getStatus());
        }
        wrapper.orderByDesc(OaProductItem::getCreateTime);
        return itemMapper.selectList(wrapper);
    }

    @Override
    public OaProductItem getById(String id) {
        return itemMapper.selectById(id);
    }

    @Override
    public OaProductItemVo getFormData(String id) {
        OaProductItem item = itemMapper.selectById(id);
        if (item == null) {
            return null;
        }
        OaProductItemVo vo = new OaProductItemVo();
        vo.setId(item.getId());
        vo.setProductId(item.getProductId());
        vo.setName(item.getName());
        vo.setCategoryId(item.getCategoryId());
        vo.setCategoryName(item.getCategoryName());
        vo.setSpecifications(item.getSpecifications());
        vo.setPrice(item.getPrice());
        vo.setOriginalPrice(item.getOriginalPrice());
        vo.setUnit(item.getUnit());
        vo.setStock(item.getStock());
        vo.setSoldCount(item.getSoldCount());
        vo.setRemark(item.getRemark());
        vo.setSort(item.getSort());
        vo.setStatus(item.getStatus());
        vo.setCreateBy(item.getCreateBy());
        vo.setCreateTime(item.getCreateTime());
        vo.setUpdateBy(item.getUpdateBy());
        vo.setUpdateTime(item.getUpdateTime());
        return vo;
    }

    @Override
    public Boolean insert(OaProductItemBo bo) {
        OaProductItem entity = new OaProductItem();
        entity.setProductId(bo.getProductId());
        entity.setName(bo.getName());
        entity.setCategoryId(bo.getCategoryId());
        entity.setSpecifications(bo.getSpecifications());
        entity.setPrice(bo.getPrice());
        entity.setOriginalPrice(bo.getOriginalPrice());
        entity.setUnit(bo.getUnit());
        entity.setStock(bo.getStock() != null ? bo.getStock() : 0);
        entity.setRemark(bo.getRemark());
        entity.setSort(bo.getSort() != null ? bo.getSort() : 0);
        entity.setStatus(bo.getStatus() != null ? bo.getStatus() : 1);
        entity.setCreateBy(getUsername());
        return itemMapper.insert(entity) > 0;
    }

    @Override
    public Boolean update(OaProductItemBo bo) {
        OaProductItem entity = itemMapper.selectById(bo.getId());
        if (entity == null) {
            return false;
        }
        entity.setProductId(bo.getProductId());
        entity.setName(bo.getName());
        entity.setCategoryId(bo.getCategoryId());
        entity.setSpecifications(bo.getSpecifications());
        entity.setPrice(bo.getPrice());
        entity.setOriginalPrice(bo.getOriginalPrice());
        entity.setUnit(bo.getUnit());
        if (bo.getStock() != null) {
            entity.setStock(bo.getStock());
        }
        entity.setRemark(bo.getRemark());
        if (bo.getSort() != null) {
            entity.setSort(bo.getSort());
        }
        if (bo.getStatus() != null) {
            entity.setStatus(bo.getStatus());
        }
        entity.setUpdateBy(getUsername());
        return itemMapper.updateById(entity) > 0;
    }

    @Override
    public Boolean deleteById(String id) {
        return itemMapper.deleteById(id) > 0;
    }

    @Override
    public Boolean updateStatus(String id, Integer status) {
        OaProductItem entity = itemMapper.selectById(id);
        if (entity == null) {
            return false;
        }
        entity.setStatus(status);
        entity.setUpdateBy(getUsername());
        return itemMapper.updateById(entity) > 0;
    }

    private String getUsername() {
        try {
            return StpUtil.getLoginIdAsString();
        } catch (Exception e) {
            return "system";
        }
    }
}
