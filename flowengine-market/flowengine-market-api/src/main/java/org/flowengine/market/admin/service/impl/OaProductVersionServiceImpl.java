package org.flowengine.market.admin.service.impl;

import cn.dev33.satoken.stp.StpUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.market.admin.domain.bo.OaProductVersionBo;
import org.flowengine.market.admin.domain.entity.OaProductVersion;
import org.flowengine.market.admin.mapper.OaProductVersionMapper;
import org.flowengine.market.admin.service.IOaProductVersionService;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 产品版本 Service实现
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OaProductVersionServiceImpl implements IOaProductVersionService {

    private final OaProductVersionMapper versionMapper;

    @Override
    public IPage<OaProductVersion> queryPageList(OaProductVersionBo bo) {
        LambdaQueryWrapper<OaProductVersion> wrapper = new LambdaQueryWrapper<>();
        if (bo.getProductId() != null) {
            wrapper.eq(OaProductVersion::getProductId, bo.getProductId());
        }
        if (bo.getName() != null && !bo.getName().isBlank()) {
            wrapper.like(OaProductVersion::getName, bo.getName());
        }
        wrapper.orderByAsc(OaProductVersion::getCreateTime);
        Page<OaProductVersion> page = new Page<>(bo.getPageNum(), bo.getPageSize());
        return versionMapper.selectPage(page, wrapper);
    }

    @Override
    public OaProductVersion getById(String id) {
        return versionMapper.selectById(id);
    }

    @Override
    public Boolean insert(OaProductVersionBo bo) {
        OaProductVersion entity = new OaProductVersion();
        entity.setName(bo.getName());
        entity.setPriceColor(bo.getPriceColor());
        entity.setComment(bo.getComment());
        entity.setRecommend(bo.getRecommend());
        entity.setUrl(bo.getUrl());
        entity.setReferencePrice(bo.getReferencePrice());
        entity.setCopywriting(bo.getCopywriting());
        entity.setIntroduction(bo.getIntroduction());
        entity.setBtnList(bo.getBtnList());
        entity.setSucessList(bo.getSucessList());
        entity.setParameter(bo.getParameter());
        entity.setProductId(bo.getProductId());
        entity.setFileList(bo.getFileList());
        entity.setCreateBy(getUsername());
        return versionMapper.insert(entity) > 0;
    }

    @Override
    public Boolean update(OaProductVersionBo bo) {
        OaProductVersion entity = versionMapper.selectById(bo.getId());
        if (entity == null) {
            return false;
        }
        entity.setName(bo.getName());
        entity.setPriceColor(bo.getPriceColor());
        entity.setComment(bo.getComment());
        entity.setRecommend(bo.getRecommend());
        entity.setUrl(bo.getUrl());
        entity.setReferencePrice(bo.getReferencePrice());
        entity.setCopywriting(bo.getCopywriting());
        entity.setIntroduction(bo.getIntroduction());
        entity.setBtnList(bo.getBtnList());
        entity.setSucessList(bo.getSucessList());
        entity.setParameter(bo.getParameter());
        entity.setFileList(bo.getFileList());
        entity.setUpdateBy(getUsername());
        return versionMapper.updateById(entity) > 0;
    }

    @Override
    public Boolean deleteById(String id) {
        return versionMapper.deleteById(id) > 0;
    }

    @Override
    public List<OaProductVersion> queryByProductId(String productId) {
        LambdaQueryWrapper<OaProductVersion> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(OaProductVersion::getProductId, productId);
        wrapper.orderByAsc(OaProductVersion::getCreateTime);
        return versionMapper.selectList(wrapper);
    }

    private String getUsername() {
        try {
            return StpUtil.getLoginIdAsString();
        } catch (Exception e) {
            return "system";
        }
    }
}
