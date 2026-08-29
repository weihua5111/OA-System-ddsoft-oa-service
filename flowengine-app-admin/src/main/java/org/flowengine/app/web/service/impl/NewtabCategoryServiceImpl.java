package org.flowengine.app.web.service.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.collection.CollUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.app.web.domain.bo.NewtabCategoryBo;
import org.flowengine.app.web.domain.entity.NewtabCategory;
import org.flowengine.app.web.domain.vo.NewtabCategoryVo;
import org.flowengine.app.web.mapper.NewtabCategoryMapper;
import org.flowengine.app.web.service.INewtabCategoryService;
import org.flowengine.common.core.utils.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 新标签页分类Service实现
 */
@Slf4j
@RequiredArgsConstructor
@Service
public class NewtabCategoryServiceImpl extends ServiceImpl<NewtabCategoryMapper, NewtabCategory>
        implements INewtabCategoryService {

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createCategory(NewtabCategoryBo bo) {
        NewtabCategory entity = new NewtabCategory();
        BeanUtil.copyProperties(bo, entity);

        // 处理祖籍列表
        if (entity.getParentId() != null && entity.getParentId() > 0) {
            NewtabCategory parent = baseMapper.selectById(entity.getParentId());
            if (parent != null) {
                entity.setAncestors(parent.getAncestors() + "," + parent.getId());
            }
        } else {
            entity.setParentId(0L);
            entity.setAncestors("0");
        }

        if (entity.getSort() == null) {
            entity.setSort(0);
        }

        baseMapper.insert(entity);
        return entity.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateCategory(NewtabCategoryBo bo) {
        if (bo.getId() == null) return false;

        NewtabCategory entity = new NewtabCategory();
        entity.setId(bo.getId());
        BeanUtil.copyProperties(bo, entity);

        // 处理祖籍列表
        if (entity.getParentId() != null && entity.getParentId() > 0) {
            NewtabCategory parent = baseMapper.selectById(entity.getParentId());
            if (parent != null) {
                entity.setAncestors(parent.getAncestors() + "," + parent.getId());
            }
        } else {
            entity.setParentId(0L);
            entity.setAncestors("0");
        }

        LambdaUpdateWrapper<NewtabCategory> wrapper = new LambdaUpdateWrapper<>();
        wrapper.set(!StringUtils.isEmpty(entity.getName()), NewtabCategory::getName, entity.getName())
                .set(entity.getParentId() != null, NewtabCategory::getParentId, entity.getParentId())
                .set(!StringUtils.isEmpty(entity.getAncestors()), NewtabCategory::getAncestors, entity.getAncestors())
                .set(entity.getSort() != null, NewtabCategory::getSort, entity.getSort())
                .set(!StringUtils.isEmpty(entity.getIcon()), NewtabCategory::getIcon, entity.getIcon())
                .set(!StringUtils.isEmpty(entity.getRemark()), NewtabCategory::getRemark, entity.getRemark())
                .eq(NewtabCategory::getId, bo.getId());
        return baseMapper.update(null, wrapper) > 0;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteCategory(Long id) {
        // 检查是否有子分类
        LambdaQueryWrapper<NewtabCategory> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(NewtabCategory::getParentId, id)
                .eq(NewtabCategory::getDelFlag, 0);
        long count = baseMapper.selectCount(wrapper);
        if (count > 0) {
            throw new RuntimeException("该分类下存在子分类，无法删除");
        }
        return baseMapper.deleteById(id) > 0;
    }

    @Override
    public NewtabCategoryVo getCategoryById(Long id) {
        NewtabCategory entity = baseMapper.selectById(id);
        if (entity == null) return null;
        return convertEntityToVo(entity);
    }

    @Override
    public List<NewtabCategoryVo> queryPage(NewtabCategoryBo bo) {
        LambdaQueryWrapper<NewtabCategory> wrapper = new LambdaQueryWrapper<>();
        wrapper.like(!StringUtils.isEmpty(bo.getName()), NewtabCategory::getName, bo.getName())
                .eq(bo.getParentId() != null, NewtabCategory::getParentId, bo.getParentId())
                .eq(NewtabCategory::getDelFlag, 0)
                .orderByAsc(NewtabCategory::getSort)
                .orderByDesc(NewtabCategory::getCreateTime);
        List<NewtabCategory> list = baseMapper.selectList(wrapper);
        return list.stream().map(this::convertEntityToVo).toList();
    }

    @Override
    public List<NewtabCategoryVo> queryList() {
        LambdaQueryWrapper<NewtabCategory> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(NewtabCategory::getDelFlag, 0)
                .orderByAsc(NewtabCategory::getSort)
                .orderByDesc(NewtabCategory::getCreateTime);
        List<NewtabCategory> list = baseMapper.selectList(wrapper);
        return list.stream().map(this::convertEntityToVo).toList();
    }

    @Override
    public List<NewtabCategoryVo> getTreeList() {
        List<NewtabCategoryVo> allList = queryList();
        return buildTree(allList, 0L);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateSort(List<Long> categoryIds) {
        if (CollUtil.isEmpty(categoryIds)) return true;

        for (int i = 0; i < categoryIds.size(); i++) {
            LambdaUpdateWrapper<NewtabCategory> wrapper = new LambdaUpdateWrapper<>();
            wrapper.eq(NewtabCategory::getId, categoryIds.get(i))
                    .set(NewtabCategory::getSort, i);
            baseMapper.update(null, wrapper);
        }
        return true;
    }

    private List<NewtabCategoryVo> buildTree(List<NewtabCategoryVo> allList, Long parentId) {
        return allList.stream()
                .filter(item -> (item.getParentId() == null && parentId == 0)
                        || (item.getParentId() != null && item.getParentId().equals(parentId)))
                .peek(item -> {
                    List<NewtabCategoryVo> children = buildTree(allList, item.getId());
                    if (CollUtil.isNotEmpty(children)) {
                        item.setChildren(children);
                    }
                })
                .collect(Collectors.toList());
    }

    private NewtabCategoryVo convertEntityToVo(NewtabCategory entity) {
        NewtabCategoryVo vo = BeanUtil.copyProperties(entity, NewtabCategoryVo.class);

        // 获取父分类名称
        if (entity.getParentId() != null && entity.getParentId() > 0) {
            NewtabCategory parent = baseMapper.selectById(entity.getParentId());
            if (parent != null) {
                vo.setParentName(parent.getName());
            }
        }

        return vo;
    }
}
