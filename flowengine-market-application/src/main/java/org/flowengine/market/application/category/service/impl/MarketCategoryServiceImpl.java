package org.flowengine.market.application.category.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.market.admin.domain.entity.OaProductCategory;
import org.flowengine.market.admin.mapper.OaProductCategoryMapper;
import org.flowengine.market.application.category.service.MarketCategoryService;
import org.flowengine.market.application.common.vo.MarketCategoryVO;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 市场分类服务实现类
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Slf4j
@Service
@Primary
@RequiredArgsConstructor
public class MarketCategoryServiceImpl implements MarketCategoryService {

    private final OaProductCategoryMapper categoryMapper;

    @Override
    public List<MarketCategoryVO> getCategoryList(String module) {
        log.info("查询分类列表, module={}", module);

        if (!StringUtils.hasText(module)) {
            return new ArrayList<>();
        }

        List<OaProductCategory> categories = categoryMapper.selectList(null);
        return categories.stream()
            .filter(c -> module.equals(c.getCategoryType()))
            .map(this::toVO)
            .collect(Collectors.toList());
    }

    @Override
    public List<MarketCategoryVO> getAllCategories() {
        log.info("查询所有分类");

        List<OaProductCategory> categories = categoryMapper.selectList(null);
        return categories.stream()
            .map(this::toVO)
            .collect(Collectors.toList());
    }

    private MarketCategoryVO toVO(OaProductCategory category) {
        MarketCategoryVO vo = new MarketCategoryVO();
        vo.setId(category.getId());
        vo.setCategoryName(category.getCategoryName());
        vo.setParentId(category.getParentId());
        vo.setSort(category.getOrderNum());
        vo.setStatus(category.getStatus());
        vo.setRemark(category.getDescription());
        vo.setCreateTime(category.getCreateTime());
        return vo;
    }
}
