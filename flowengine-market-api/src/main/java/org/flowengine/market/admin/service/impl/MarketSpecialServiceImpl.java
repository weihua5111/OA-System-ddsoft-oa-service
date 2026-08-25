package org.flowengine.market.admin.service.impl;

import cn.dev33.satoken.stp.StpUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.market.admin.domain.bo.MarketSpecialBo;
import org.flowengine.market.admin.domain.entity.MarketSpecial;
import org.flowengine.market.admin.mapper.MarketSpecialMapper;
import org.flowengine.market.admin.service.IMarketSpecialService;
import org.flowengine.common.core.utils.StringUtils;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 专题 Service实现
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MarketSpecialServiceImpl implements IMarketSpecialService {

    private final MarketSpecialMapper mapper;

    @Override
    public IPage<MarketSpecial> queryPageList(MarketSpecialBo bo) {
        LambdaQueryWrapper<MarketSpecial> wrapper = buildQueryWrapper(bo);
        wrapper.orderByDesc(MarketSpecial::getSortOrder)
                .orderByDesc(MarketSpecial::getCreateTime);
        Page<MarketSpecial> page = new Page<>(bo.getPageNum(), bo.getPageSize());
        return mapper.selectPage(page, wrapper);
    }

    @Override
    public List<MarketSpecial> queryList(MarketSpecialBo bo) {
        LambdaQueryWrapper<MarketSpecial> wrapper = buildQueryWrapper(bo);
        wrapper.orderByDesc(MarketSpecial::getSortOrder)
                .orderByDesc(MarketSpecial::getCreateTime);
        return mapper.selectList(wrapper);
    }

    @Override
    public MarketSpecial getById(String id) {
        return mapper.selectById(id);
    }

    @Override
    public Boolean insert(MarketSpecialBo bo) {
        MarketSpecial entity = new MarketSpecial();
        entity.setName(bo.getName());
        entity.setTitle(bo.getTitle());
        entity.setSubTitle(bo.getSubTitle());
        entity.setIconUrl(bo.getIconUrl());
        entity.setCoverImage(bo.getCoverImage());
        entity.setRouteUrl(bo.getRouteUrl());
        entity.setDescription(bo.getDescription());
        entity.setContent(bo.getContent());
        entity.setSortOrder(bo.getSortOrder());
        entity.setStatus(bo.getStatus() != null ? bo.getStatus() : "1");
        entity.setViewCount(0);
        entity.setLikeCount(0);
        entity.setEnableAuth(bo.getEnableAuth());
        entity.setAuthDeptIds(bo.getAuthDeptIds());
        entity.setAuthUserIds(bo.getAuthUserIds());
        entity.setCreateBy(getUsername());
        return mapper.insert(entity) > 0;
    }

    @Override
    public Boolean update(MarketSpecialBo bo) {
        MarketSpecial entity = mapper.selectById(bo.getId());
        if (entity == null) {
            return false;
        }
        entity.setName(bo.getName());
        entity.setTitle(bo.getTitle());
        entity.setSubTitle(bo.getSubTitle());
        entity.setIconUrl(bo.getIconUrl());
        entity.setCoverImage(bo.getCoverImage());
        entity.setRouteUrl(bo.getRouteUrl());
        entity.setDescription(bo.getDescription());
        entity.setContent(bo.getContent());
        entity.setSortOrder(bo.getSortOrder());
        entity.setStatus(bo.getStatus());
        entity.setEnableAuth(bo.getEnableAuth());
        entity.setAuthDeptIds(bo.getAuthDeptIds());
        entity.setAuthUserIds(bo.getAuthUserIds());
        entity.setUpdateBy(getUsername());
        return mapper.updateById(entity) > 0;
    }

    @Override
    public Boolean deleteById(String id) {
        return mapper.deleteById(id) > 0;
    }

    @Override
    public Boolean deleteByIds(List<String> ids) {
        if (ids == null || ids.isEmpty()) {
            return true;
        }
        return mapper.deleteBatchIds(ids) > 0;
    }

    @Override
    public Boolean view(String id) {
        MarketSpecial entity = mapper.selectById(id);
        if (entity == null) {
            return false;
        }
        entity.setViewCount(entity.getViewCount() == null ? 1 : entity.getViewCount() + 1);
        return mapper.updateById(entity) > 0;
    }

    @Override
    public Boolean like(String id) {
        MarketSpecial entity = mapper.selectById(id);
        if (entity == null) {
            return false;
        }
        entity.setLikeCount(entity.getLikeCount() == null ? 1 : entity.getLikeCount() + 1);
        return mapper.updateById(entity) > 0;
    }

    private LambdaQueryWrapper<MarketSpecial> buildQueryWrapper(MarketSpecialBo bo) {
        LambdaQueryWrapper<MarketSpecial> wrapper = new LambdaQueryWrapper<>();
        if (StringUtils.isNotBlank(bo.getName())) {
            wrapper.like(MarketSpecial::getName, bo.getName());
        }
        if (StringUtils.isNotBlank(bo.getTitle())) {
            wrapper.like(MarketSpecial::getTitle, bo.getTitle());
        }
        if (StringUtils.isNotBlank(bo.getRouteUrl())) {
            wrapper.eq(MarketSpecial::getRouteUrl, bo.getRouteUrl());
        }
        if (StringUtils.isNotBlank(bo.getStatus())) {
            wrapper.eq(MarketSpecial::getStatus, bo.getStatus());
        }
        return wrapper;
    }

    private String getUsername() {
        try {
            return StpUtil.getLoginIdAsString();
        } catch (Exception e) {
            return "system";
        }
    }
}
