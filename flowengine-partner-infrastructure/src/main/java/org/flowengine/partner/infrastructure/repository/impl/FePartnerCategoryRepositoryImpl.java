package org.flowengine.partner.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerCategory;
import org.flowengine.partner.domain.query.FePartnerCategoryQuery;
import org.flowengine.partner.domain.repository.FePartnerCategoryRepository;
import org.flowengine.partner.infrastructure.mapper.FePartnerCategoryMapper;
import org.flowengine.partner.infrastructure.persistence.FePartnerCategoryPO;
import org.flowengine.partner.infrastructure.persistence.converter.FePartnerCategoryConverter;
import org.flowengine.partner.infrastructure.repository.support.PartnerSortSupport;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 伙伴分类仓储实现。
 * 20261115-chenweihua：显式 del_flag 条件与显式逻辑删除（不加 @TableLogic）。
 * 分类是树，默认排序按 sort 升序 + id 升序（便于前端建树）；指定排序字段时走白名单。
 */
@RequiredArgsConstructor
@Repository
public class FePartnerCategoryRepositoryImpl implements FePartnerCategoryRepository {

    private final FePartnerCategoryMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    private static final Map<String, SFunction<FePartnerCategoryPO, ?>> SORT_WHITELIST = Map.ofEntries(
            Map.entry("sort", FePartnerCategoryPO::getSort),
            Map.entry("name", FePartnerCategoryPO::getName),
            Map.entry("code", FePartnerCategoryPO::getCode),
            Map.entry("createTime", FePartnerCategoryPO::getCreateTime)
    );

    @Override
    public FePartnerCategory selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FePartnerCategoryPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FePartnerCategoryPO::getId, id)
                .eq(FePartnerCategoryPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FePartnerCategoryConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public PageResult<FePartnerCategory> selectPage(int pageNum, int pageSize, FePartnerCategoryQuery query) {
        LambdaQueryWrapper<FePartnerCategoryPO> wrapper = buildWrapper(query);
        String sort = query == null ? null : query.getSort();
        if (StringUtils.isBlank(sort)) {
            // 树形默认序：sort 升序 + id 升序
            wrapper.orderByAsc(FePartnerCategoryPO::getSort).orderByAsc(FePartnerCategoryPO::getId);
        } else {
            PartnerSortSupport.apply(wrapper, sort, query.getOrderDirection(), SORT_WHITELIST,
                    FePartnerCategoryPO::getId, FePartnerCategoryPO::getSort);
        }
        Page<FePartnerCategoryPO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FePartnerCategoryConverter::toDomain).toList(),
                poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public Long insert(FePartnerCategory entity) {
        FePartnerCategoryPO po = FePartnerCategoryConverter.toPO(entity);
        mapper.insert(po);
        entity.setId(po.getId());
        return entity.getId();
    }

    @Override
    public int update(FePartnerCategory entity) {
        return mapper.updateById(FePartnerCategoryConverter.toPO(entity));
    }

    @Override
    public int deleteByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<FePartnerCategoryPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(FePartnerCategoryPO::getId, ids)
                .eq(FePartnerCategoryPO::getDelFlag, NOT_DELETED)
                .set(FePartnerCategoryPO::getDelFlag, DELETED)
                .set(FePartnerCategoryPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public long countByCode(String type, String code, Long excludeId) {
        if (StringUtils.isBlank(code)) {
            return 0L;
        }
        LambdaQueryWrapper<FePartnerCategoryPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FePartnerCategoryPO::getType, type)
                .eq(FePartnerCategoryPO::getCode, code)
                .eq(FePartnerCategoryPO::getDelFlag, NOT_DELETED)
                .ne(excludeId != null, FePartnerCategoryPO::getId, excludeId);
        Long count = mapper.selectCount(wrapper);
        return count == null ? 0L : count;
    }

    private LambdaQueryWrapper<FePartnerCategoryPO> buildWrapper(FePartnerCategoryQuery query) {
        LambdaQueryWrapper<FePartnerCategoryPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FePartnerCategoryPO::getDelFlag, NOT_DELETED);
        if (query == null) {
            return wrapper;
        }
        wrapper.eq(StringUtils.isNotBlank(query.getType()), FePartnerCategoryPO::getType, query.getType())
                .eq(query.getParentId() != null, FePartnerCategoryPO::getParentId, query.getParentId())
                .and(StringUtils.isNotBlank(query.getKeyword()), w -> w
                        .like(FePartnerCategoryPO::getName, query.getKeyword())
                        .or().like(FePartnerCategoryPO::getCode, query.getKeyword()));
        return wrapper;
    }
}