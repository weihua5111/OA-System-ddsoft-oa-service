package org.flowengine.appbusiness.persistence.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.business.domain.repository.BusinessConfigRepository;
import org.flowengine.appbusiness.persistence.mapper.FeBusinessConfigMapper;
import org.flowengine.appbusiness.persistence.mapper.FeBusinessConfigCategoryMapper;
import org.flowengine.business.domain.po.FeBusinessConfigPO;
import org.flowengine.business.domain.po.FeBusinessConfigCategoryPO;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * 业务配置仓储实现（Infrastructure 层）
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Repository
@RequiredArgsConstructor
public class BusinessConfigRepositoryImpl implements BusinessConfigRepository {

    private final FeBusinessConfigMapper configMapper;
    private final FeBusinessConfigCategoryMapper categoryMapper;

    // ==================== Config 相关实现 ====================

    @Override
    public IPage<FeBusinessConfigPO> selectConfigPage(Page<FeBusinessConfigPO> page, FeBusinessConfigPO dto) {
        return configMapper.selectConfigPage(page, dto);
    }

    @Override
    public FeBusinessConfigPO selectConfigById(Long id) {
        return configMapper.selectConfigById(id);
    }

    @Override
    public FeBusinessConfigPO selectConfigByCode(String configCode) {
        return configMapper.selectConfigByCode(configCode);
    }

    @Override
    public List<FeBusinessConfigPO> selectByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        return configMapper.selectList(
            new LambdaQueryWrapper<FeBusinessConfigPO>()
                .in(FeBusinessConfigPO::getId, ids)
        );
    }

    @Override
    public List<FeBusinessConfigPO> selectByCategoryId(Long categoryId, Boolean enabled) {
        LambdaQueryWrapper<FeBusinessConfigPO> wrapper = new LambdaQueryWrapper<>();
        if (categoryId != null) {
            wrapper.eq(FeBusinessConfigPO::getCategoryId, categoryId);
        }
        if (enabled != null) {
            wrapper.eq(FeBusinessConfigPO::getEnabled, enabled);
        }
        wrapper.orderByAsc(FeBusinessConfigPO::getSort);
        return configMapper.selectList(wrapper);
    }

    @Override
    public Integer selectConfigCountByCategoryId(Long categoryId) {
        return configMapper.selectConfigCountByCategoryId(categoryId);
    }

    @Override
    public void insert(FeBusinessConfigPO po) {
        configMapper.insert(po);
    }

    @Override
    public void updateById(FeBusinessConfigPO po) {
        configMapper.updateById(po);
    }

    @Override
    public void deleteById(Long id) {
        configMapper.deleteById(id);
    }

    @Override
    public void deleteBatchIds(List<Long> ids) {
        configMapper.deleteBatchIds(ids);
    }

    // ==================== Category 相关实现 ====================

    @Override
    public FeBusinessConfigCategoryPO selectCategoryById(Long id) {
        return categoryMapper.selectCategoryById(id);
    }

    @Override
    public FeBusinessConfigCategoryPO selectCategoryByCode(String categoryCode) {
        return categoryMapper.selectCategoryByCode(categoryCode);
    }

    @Override
    public IPage<FeBusinessConfigCategoryPO> selectCategoryPage(Page<FeBusinessConfigCategoryPO> page, Long parentId) {
        return categoryMapper.selectCategoryPage(page, parentId);
    }

    @Override
    public Integer selectChildCountByParentId(Long parentId) {
        return categoryMapper.selectChildCountByParentId(parentId);
    }

    @Override
    public void insertCategory(FeBusinessConfigCategoryPO po) {
        categoryMapper.insert(po);
    }

    @Override
    public void updateCategoryById(FeBusinessConfigCategoryPO po) {
        categoryMapper.updateById(po);
    }

    @Override
    public void deleteCategoryById(Long id) {
        categoryMapper.deleteById(id);
    }
}
