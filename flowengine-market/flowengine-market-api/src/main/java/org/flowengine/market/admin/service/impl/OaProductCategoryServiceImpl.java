package org.flowengine.market.admin.service.impl;

import cn.dev33.satoken.stp.StpUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.market.admin.domain.bo.OaProductCategoryBo;
import org.flowengine.market.admin.domain.entity.OaProductCategory;
import org.flowengine.market.admin.domain.vo.OaProductCategoryVo;
import org.flowengine.market.admin.mapper.OaProductCategoryMapper;
import org.flowengine.market.admin.service.IOaProductCategoryService;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 产品分类 Service实现
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OaProductCategoryServiceImpl implements IOaProductCategoryService {

    private final OaProductCategoryMapper categoryMapper;

    @Override
    public IPage<OaProductCategory> queryPageList(OaProductCategoryBo bo) {
        LambdaQueryWrapper<OaProductCategory> wrapper = new LambdaQueryWrapper<>();
        if (bo.getCategoryName() != null && !bo.getCategoryName().isBlank()) {
            wrapper.like(OaProductCategory::getCategoryName, bo.getCategoryName());
        }
        if (bo.getStatus() != null) {
            wrapper.eq(OaProductCategory::getStatus, bo.getStatus());
        }
        if (bo.getParentId() != null) {
            wrapper.eq(OaProductCategory::getParentId, bo.getParentId());
        }
        wrapper.orderByAsc(OaProductCategory::getOrderNum)
                .orderByDesc(OaProductCategory::getCreateTime);
        Page<OaProductCategory> page = new Page<>(bo.getPageNum(), bo.getPageSize());
        return categoryMapper.selectPage(page, wrapper);
    }

    @Override
    public List<OaProductCategory> queryList(OaProductCategoryBo bo) {
        LambdaQueryWrapper<OaProductCategory> wrapper = new LambdaQueryWrapper<>();
        if (bo.getCategoryName() != null && !bo.getCategoryName().isBlank()) {
            wrapper.like(OaProductCategory::getCategoryName, bo.getCategoryName());
        }
        if (bo.getStatus() != null) {
            wrapper.eq(OaProductCategory::getStatus, bo.getStatus());
        }
        wrapper.orderByAsc(OaProductCategory::getOrderNum);
        return categoryMapper.selectList(wrapper);
    }

    @Override
    public List<OaProductCategoryVo> queryTreeList() {
        LambdaQueryWrapper<OaProductCategory> wrapper = new LambdaQueryWrapper<>();
        wrapper.orderByAsc(OaProductCategory::getOrderNum);
        List<OaProductCategory> allList = categoryMapper.selectList(wrapper);
        return buildTree(allList);
    }

    private List<OaProductCategoryVo> buildTree(List<OaProductCategory> list) {
        List<OaProductCategoryVo> treeList = new ArrayList<>();
        for (OaProductCategory category : list) {
            OaProductCategoryVo vo = new OaProductCategoryVo();
            vo.setId(category.getId());
            vo.setCategoryName(category.getCategoryName());
            vo.setParentId(category.getParentId());
            vo.setAncestors(category.getAncestors());
            vo.setOrderNum(category.getOrderNum());
            vo.setIcon(category.getIcon());
            vo.setDescription(category.getDescription());
            vo.setCategoryType(category.getCategoryType());
            vo.setStatus(category.getStatus());
            vo.setCreateBy(category.getCreateBy());
            vo.setCreateTime(category.getCreateTime());
            vo.setUpdateBy(category.getUpdateBy());
            vo.setUpdateTime(category.getUpdateTime());

            List<OaProductCategory> children = list.stream()
                    .filter(c -> category.getId().equals(c.getParentId()))
                    .collect(Collectors.toList());
            if (!children.isEmpty()) {
                vo.setChildren(buildTree(children));
            }
            treeList.add(vo);
        }
        return treeList;
    }

    @Override
    public OaProductCategory getById(String id) {
        return categoryMapper.selectById(id);
    }

    @Override
    public Boolean insert(OaProductCategoryBo bo) {
        OaProductCategory entity = new OaProductCategory();
        entity.setCategoryName(bo.getCategoryName());
        entity.setParentId(bo.getParentId() != null ? bo.getParentId() : "0");
        entity.setAncestors(bo.getParentId() != null ? bo.getParentId() : "0");
        entity.setOrderNum(bo.getOrderNum() != null ? bo.getOrderNum() : 0);
        entity.setIcon(bo.getIcon());
        entity.setDescription(bo.getDescription());
        entity.setCategoryType(bo.getCategoryType() != null ? bo.getCategoryType() : "1");
        entity.setStatus(bo.getStatus() != null ? bo.getStatus() : 0);
        entity.setCreateBy(getUsername());
        return categoryMapper.insert(entity) > 0;
    }

    @Override
    public Boolean update(OaProductCategoryBo bo) {
        OaProductCategory entity = categoryMapper.selectById(bo.getId());
        if (entity == null) {
            return false;
        }
        entity.setCategoryName(bo.getCategoryName());
        entity.setOrderNum(bo.getOrderNum());
        entity.setIcon(bo.getIcon());
        entity.setDescription(bo.getDescription());
        entity.setCategoryType(bo.getCategoryType());
        entity.setStatus(bo.getStatus());
        entity.setUpdateBy(getUsername());
        return categoryMapper.updateById(entity) > 0;
    }

    @Override
    public Boolean deleteById(String id) {
        return categoryMapper.deleteById(id) > 0;
    }

    @Override
    public Boolean checkUnique(OaProductCategoryBo bo) {
        LambdaQueryWrapper<OaProductCategory> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(OaProductCategory::getCategoryName, bo.getCategoryName());
        if (bo.getId() != null) {
            wrapper.ne(OaProductCategory::getId, bo.getId());
        }
        return categoryMapper.selectCount(wrapper) == 0;
    }

    private String getUsername() {
        try {
            return StpUtil.getLoginIdAsString();
        } catch (Exception e) {
            return "system";
        }
    }
}
