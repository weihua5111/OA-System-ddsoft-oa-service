package org.flowengine.market.admin.service.impl;

import cn.dev33.satoken.stp.StpUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.market.admin.domain.bo.OaProductIntroDiffBo;
import org.flowengine.market.admin.domain.entity.OaProductIntroDiff;
import org.flowengine.market.admin.mapper.OaProductIntroDiffMapper;
import org.flowengine.market.admin.service.IOaProductIntroDiffService;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 产品自定义配置 Service实现
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OaProductIntroDiffServiceImpl implements IOaProductIntroDiffService {

    private final OaProductIntroDiffMapper introDiffMapper;

    @Override
    public IPage<OaProductIntroDiff> queryPageList(OaProductIntroDiffBo bo) {
        LambdaQueryWrapper<OaProductIntroDiff> wrapper = new LambdaQueryWrapper<>();
        if (bo.getProductId() != null) {
            wrapper.eq(OaProductIntroDiff::getProductId, bo.getProductId());
        }
        if (bo.getTitle() != null && !bo.getTitle().isBlank()) {
            wrapper.like(OaProductIntroDiff::getTitle, bo.getTitle());
        }
        wrapper.orderByAsc(OaProductIntroDiff::getSort);
        Page<OaProductIntroDiff> page = new Page<>(bo.getPageNum(), bo.getPageSize());
        return introDiffMapper.selectPage(page, wrapper);
    }

    @Override
    public OaProductIntroDiff getById(String id) {
        return introDiffMapper.selectById(id);
    }

    @Override
    public Boolean insert(OaProductIntroDiffBo bo) {
        OaProductIntroDiff entity = new OaProductIntroDiff();
        entity.setTitle(bo.getTitle());
        entity.setSort(bo.getSort() != null ? bo.getSort() : 0);
        entity.setInfo(bo.getInfo());
        entity.setFunctionList(bo.getFunctionList());
        entity.setProductId(bo.getProductId());
        entity.setCreateBy(getUsername());
        return introDiffMapper.insert(entity) > 0;
    }

    @Override
    public Boolean update(OaProductIntroDiffBo bo) {
        OaProductIntroDiff entity = introDiffMapper.selectById(bo.getId());
        if (entity == null) {
            return false;
        }
        entity.setTitle(bo.getTitle());
        entity.setSort(bo.getSort());
        entity.setInfo(bo.getInfo());
        entity.setFunctionList(bo.getFunctionList());
        entity.setUpdateBy(getUsername());
        return introDiffMapper.updateById(entity) > 0;
    }

    @Override
    public Boolean deleteById(String id) {
        return introDiffMapper.deleteById(id) > 0;
    }

    @Override
    public List<OaProductIntroDiff> queryByProductId(String productId) {
        LambdaQueryWrapper<OaProductIntroDiff> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(OaProductIntroDiff::getProductId, productId);
        wrapper.orderByAsc(OaProductIntroDiff::getSort);
        return introDiffMapper.selectList(wrapper);
    }

    private String getUsername() {
        try {
            return StpUtil.getLoginIdAsString();
        } catch (Exception e) {
            return "system";
        }
    }
}
