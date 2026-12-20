package org.flowengine.asset.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.asset.domain.model.entity.CategoryAttr;
import org.flowengine.asset.domain.model.repository.CategoryAttrRepository;
import org.flowengine.infrastructure.asset.mapper.CategoryAttrMapper;
import org.flowengine.infrastructure.asset.persistence.CategoryAttrPO;
import org.flowengine.infrastructure.asset.persistence.PoBridge;
import org.flowengine.infrastructure.asset.persistence.RevisionWriter;
import org.flowengine.common.core.exception.ServiceException;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class CategoryAttrRepositoryImpl implements CategoryAttrRepository {

    private final CategoryAttrMapper mapper;

    @Override
    public CategoryAttr save(CategoryAttr attr) {
        CategoryAttrPO po = PoBridge.toPo(attr, CategoryAttrPO.class);
        if (po.getId() == null) {
            mapper.insert(po);
        } else {
            int expected = attr.getRevision() == null ? 0 : attr.getRevision();
            if (RevisionWriter.update(mapper, po, expected) == 0) {
                throw new ServiceException("[ASSET_005] 属性模板已被他人修改，请刷新后重试");
            }
        }
        attr.setId(po.getId());
        return attr;
    }

    @Override
    public Optional<CategoryAttr> findById(Long id) {
        return Optional.ofNullable(mapper.selectById(id))
                .map(po -> PoBridge.toDomain(po, CategoryAttr.class));
    }

    @Override
    public List<CategoryAttr> findByCategoryId(String tenantId, Long categoryId) {
        return PoBridge.toDomains(mapper.selectList(new LambdaQueryWrapper<CategoryAttrPO>()
                .eq(CategoryAttrPO::getTenantId, tenantId)
                .eq(CategoryAttrPO::getCategoryId, categoryId)
                .eq(CategoryAttrPO::getDelFlag, "0")
                .orderByAsc(CategoryAttrPO::getSortOrder)), CategoryAttr.class);
    }

    @Override
    public List<CategoryAttr> findByIds(String tenantId, List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        return PoBridge.toDomains(mapper.selectList(new LambdaQueryWrapper<CategoryAttrPO>()
                .eq(CategoryAttrPO::getTenantId, tenantId)
                .eq(CategoryAttrPO::getDelFlag, "0")
                .in(CategoryAttrPO::getId, ids)), CategoryAttr.class);
    }

    @Override
    public void logicalDeleteById(Long id) {
        mapper.update(new CategoryAttrPO(), new LambdaUpdateWrapper<CategoryAttrPO>()
                .eq(CategoryAttrPO::getId, id)
                .set(CategoryAttrPO::getDelFlag, "1"));
    }
}
