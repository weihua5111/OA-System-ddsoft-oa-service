package org.flowengine.workflow.infrastructure.adapter;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.model.definition.Category;
import org.flowengine.workflow.domain.repository.CategoryRepository;
import org.flowengine.workflow.infrastructure.workflow.mapper.CategoryMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.CategoryPO;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * 流程分类仓储适配器实现
 *
 * 开发时间：2026-09-04
 * 职责：将分类领域模型与持久化模型互转，通过 Mapper 操作数据库
 */
@Component
@RequiredArgsConstructor
public class CategoryRepositoryAdapter implements CategoryRepository {

    private final CategoryMapper categoryMapper;

    @Override
    public List<Category> findAllActive() {
        LambdaQueryWrapper<CategoryPO> wrapper = new LambdaQueryWrapper<CategoryPO>()
                .eq(CategoryPO::getDelFlag, 0)
                .orderByAsc(CategoryPO::getSort);
        return categoryMapper.selectList(wrapper).stream()
                .map(this::toDomain)
                .collect(Collectors.toList());
    }

    @Override
    public Optional<Category> findById(Long id) {
        CategoryPO po = categoryMapper.selectById(id);
        return Optional.ofNullable(po).map(this::toDomain);
    }

    @Override
    public List<Category> findAllIncludingNullDelFlag() {
        return categoryMapper.selectAll().stream()
                .map(this::toDomain)
                .collect(Collectors.toList());
    }

    @Override
    public Optional<Category> findByCategoryId(String categoryId) {
        CategoryPO po = categoryMapper.selectByCategoryId(categoryId);
        return Optional.ofNullable(po).map(this::toDomain);
    }

    @Override
    public List<Category> findByParentId(String parentId) {
        return categoryMapper.selectByParentId(parentId).stream()
                .map(this::toDomain)
                .collect(Collectors.toList());
    }

    @Override
    public Optional<Category> findByIdAsString(String idAsText) {
        CategoryPO po = categoryMapper.selectByIdAsString(idAsText);
        return Optional.ofNullable(po).map(this::toDomain);
    }

    @Override
    public List<Category> findByCategoryIds(Collection<String> businessIds) {
        return categoryMapper.selectBatchIdsByCategoryId(businessIds).stream()
                .map(this::toDomain)
                .collect(Collectors.toList());
    }

    @Override
    public List<Category> findPage(String name, String parentId, int pageNo, int pageSize) {
        LambdaQueryWrapper<CategoryPO> wrapper = new LambdaQueryWrapper<CategoryPO>()
                .eq(CategoryPO::getDelFlag, 0);
        if (name != null && !name.isBlank()) {
            wrapper.like(CategoryPO::getCategoryName, name);
        }
        if (parentId != null && !parentId.isBlank()) {
            wrapper.eq(CategoryPO::getParentId, parentId);
        }
        wrapper.orderByAsc(CategoryPO::getSort).orderByAsc(CategoryPO::getId);

        Page<CategoryPO> page = categoryMapper.selectPage(
                new Page<>(pageNo, pageSize), wrapper);
        return page.getRecords().stream()
                .map(this::toDomain)
                .collect(Collectors.toList());
    }

    @Override
    public long count(String name, String parentId) {
        LambdaQueryWrapper<CategoryPO> wrapper = new LambdaQueryWrapper<CategoryPO>()
                .eq(CategoryPO::getDelFlag, 0);
        if (name != null && !name.isBlank()) {
            wrapper.like(CategoryPO::getCategoryName, name);
        }
        if (parentId != null && !parentId.isBlank()) {
            wrapper.eq(CategoryPO::getParentId, parentId);
        }
        return categoryMapper.selectCount(wrapper);
    }

    @Override
    public Category save(Category category) {
        CategoryPO po = toPO(category);
        categoryMapper.insert(po);
        return toDomain(po);
    }

    @Override
    public Category update(Category category) {
        CategoryPO po = toPO(category);
        categoryMapper.updateById(po);
        return toDomain(po);
    }

    /**
     * 按显式列更新，支持将 parentId 置为 null（顶级分类）
     * 只更新 category 对象中非 null 的字段；parentId 根据 parentIdExplicitlyProvided 决定是否写入
     */
    @Override
    public int updateColumns(Category category, boolean parentIdExplicitlyProvided) {
        UpdateWrapper<CategoryPO> wrapper = new UpdateWrapper<>();
        wrapper.eq("id", category.getId());

        if (parentIdExplicitlyProvided) {
            wrapper.set("parent_id", category.getParentId());
        }
        if (category.getCategoryName() != null) {
            wrapper.set("category_name", category.getCategoryName());
        }
        if (category.getCategoryCode() != null) {
            wrapper.set("category_code", category.getCategoryCode());
        }
        if (category.getSort() != null) {
            wrapper.set("sort", category.getSort());
        }
        if (category.getIcon() != null) {
            wrapper.set("icon", category.getIcon());
        }
        if (category.getColor() != null) {
            wrapper.set("color", category.getColor());
        }
        if (category.getStatus() != null) {
            wrapper.set("status", category.getStatus());
        }
        if (category.getRemark() != null) {
            wrapper.set("remark", category.getRemark());
        }
        return categoryMapper.update(null, wrapper);
    }

    @Override
    public void deleteById(Long id) {
        CategoryPO po = categoryMapper.selectById(id);
        if (po != null) {
            po.setDelFlag(1);
            categoryMapper.updateById(po);
        }
    }

    /**
     * 持久化模型转领域模型
     */
    private Category toDomain(CategoryPO po) {
        if (po == null) {
            return null;
        }
        return Category.builder()
                .id(po.getId())
                .categoryId(po.getCategoryId())
                .categoryName(po.getCategoryName())
                .categoryCode(po.getCategoryCode())
                .parentId(po.getParentId())
                .categoryType(po.getCategoryType())
                .sort(po.getSort())
                .icon(po.getIcon())
                .color(po.getColor())
                .status(po.getStatus())
                .tenantId(po.getTenantId())
                .createBy(po.getCreateBy())
                .createTime(po.getCreateTime())
                .updateBy(po.getUpdateBy())
                .updateTime(po.getUpdateTime())
                .delFlag(po.getDelFlag())
                .remark(po.getRemark())
                .build();
    }

    /**
     * 领域模型转持久化模型
     */
    private CategoryPO toPO(Category category) {
        if (category == null) {
            return null;
        }
        CategoryPO po = new CategoryPO();
        po.setId(category.getId());
        po.setCategoryId(category.getCategoryId());
        po.setCategoryName(category.getCategoryName());
        po.setCategoryCode(category.getCategoryCode());
        po.setParentId(category.getParentId());
        po.setCategoryType(category.getCategoryType());
        po.setSort(category.getSort());
        po.setIcon(category.getIcon());
        po.setColor(category.getColor());
        po.setStatus(category.getStatus());
        po.setTenantId(category.getTenantId());
        po.setCreateBy(category.getCreateBy());
        po.setCreateTime(category.getCreateTime());
        po.setUpdateBy(category.getUpdateBy());
        po.setUpdateTime(category.getUpdateTime());
        po.setDelFlag(category.getDelFlag());
        po.setRemark(category.getRemark());
        return po;
    }

    // ==================== AD-002 第五批新增（ProcessDefinitionApplicationService 注入端口化，薄委托） ====================

    /** {@inheritDoc} BaseMapper.selectBatchIds 按主键批量查原样转交，逐字段转换。 */
    @Override
    public List<Category> findByIds(Collection<Long> ids) {
        List<CategoryPO> poList = categoryMapper.selectBatchIds(ids);
        if (poList == null) {
            return List.of();
        }
        return poList.stream()
                .map(this::toDomain)
                .collect(Collectors.toList());
    }

    // ==================== AD-002 第十二批新增（CategoryStatistics 注入端口化，薄委托） ====================

    /** {@inheritDoc} Wrapper 条件逐字沿用迁移前 CategoryStatisticsApplicationService 的直拼。 */
    @Override
    public long countNotDeleted() {
        return categoryMapper.selectCount(
                com.baomidou.mybatisplus.core.toolkit.Wrappers.<CategoryPO>lambdaQuery()
                        .eq(CategoryPO::getDelFlag, 0)
        );
    }

    /** {@inheritDoc} 条件顺序 delFlag→status 逐字保留。 */
    @Override
    public long countNotDeletedAndPublished() {
        return categoryMapper.selectCount(
                com.baomidou.mybatisplus.core.toolkit.Wrappers.<CategoryPO>lambdaQuery()
                        .eq(CategoryPO::getDelFlag, 0)
                        .eq(CategoryPO::getStatus, 1)
        );
    }
}
