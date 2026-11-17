package org.flowengine.partner.procurement.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.infrastructure.repository.support.PartnerSortSupport;
import org.flowengine.partner.procurement.domain.entity.FeTenderProject;
import org.flowengine.partner.procurement.domain.query.FeTenderProjectQuery;
import org.flowengine.partner.procurement.domain.repository.FeTenderProjectRepository;
import org.flowengine.partner.procurement.infrastructure.persistence.FeTenderProjectPO;
import org.flowengine.partner.procurement.infrastructure.persistence.converter.FeTenderProjectConverter;
import org.flowengine.partner.procurement.infrastructure.persistence.mapper.FeTenderProjectMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * 招标项目仓储实现（06 卷）。20261117-chenweihua：显式 del_flag 条件与逻辑删除；零 XML、零裸 SQL；
 * selectById 用 PK eq selectOne（主键唯一，免 .last）；排序走白名单内存安全列。
 */
@RequiredArgsConstructor
@Repository
public class FeTenderProjectRepositoryImpl implements FeTenderProjectRepository {

    private final FeTenderProjectMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    private static final Map<String, SFunction<FeTenderProjectPO, ?>> SORT_WHITELIST = Map.ofEntries(
            Map.entry("code", FeTenderProjectPO::getCode),
            Map.entry("name", FeTenderProjectPO::getName),
            Map.entry("budget", FeTenderProjectPO::getBudget),
            Map.entry("estimate", FeTenderProjectPO::getEstimate),
            Map.entry("cap", FeTenderProjectPO::getCap),
            Map.entry("status", FeTenderProjectPO::getStatus),
            Map.entry("planYear", FeTenderProjectPO::getPlanYear),
            Map.entry("createdAt", FeTenderProjectPO::getCreatedAt),
            Map.entry("createTime", FeTenderProjectPO::getCreateTime)
    );

    @Override
    public FeTenderProject selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FeTenderProjectPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeTenderProjectPO::getId, id).eq(FeTenderProjectPO::getDelFlag, NOT_DELETED);
        return FeTenderProjectConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public PageResult<FeTenderProject> selectPage(int pageNum, int pageSize, FeTenderProjectQuery query) {
        LambdaQueryWrapper<FeTenderProjectPO> wrapper = buildWrapper(query);
        PartnerSortSupport.apply(wrapper, query == null ? null : query.getSort(),
                query == null ? null : query.getOrderDirection(), SORT_WHITELIST,
                FeTenderProjectPO::getId, FeTenderProjectPO::getCreateTime);
        Page<FeTenderProjectPO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FeTenderProjectConverter::toDomain).toList(),
                poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public List<FeTenderProject> selectAll() {
        LambdaQueryWrapper<FeTenderProjectPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeTenderProjectPO::getDelFlag, NOT_DELETED).orderByAsc(FeTenderProjectPO::getId);
        return mapper.selectList(wrapper).stream().map(FeTenderProjectConverter::toDomain).toList();
    }

    @Override
    public List<FeTenderProject> selectByIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        LambdaQueryWrapper<FeTenderProjectPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeTenderProjectPO::getDelFlag, NOT_DELETED).in(FeTenderProjectPO::getId, ids)
                .orderByAsc(FeTenderProjectPO::getId);
        return mapper.selectList(wrapper).stream().map(FeTenderProjectConverter::toDomain).toList();
    }

    @Override
    public int insert(FeTenderProject entity) {
        FeTenderProjectPO po = FeTenderProjectConverter.toPO(entity);
        int rows = mapper.insert(po);
        entity.setId(po.getId());
        return rows;
    }

    @Override
    public int update(FeTenderProject entity) {
        return mapper.updateById(FeTenderProjectConverter.toPO(entity));
    }

    @Override
    public int deleteByIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<FeTenderProjectPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(FeTenderProjectPO::getId, ids).eq(FeTenderProjectPO::getDelFlag, NOT_DELETED)
                .set(FeTenderProjectPO::getDelFlag, DELETED)
                .set(FeTenderProjectPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    private LambdaQueryWrapper<FeTenderProjectPO> buildWrapper(FeTenderProjectQuery query) {
        LambdaQueryWrapper<FeTenderProjectPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeTenderProjectPO::getDelFlag, NOT_DELETED);
        if (query == null) {
            return wrapper;
        }
        wrapper.eq(StringUtils.isNotBlank(query.getCategory()), FeTenderProjectPO::getCategory, query.getCategory())
                .eq(StringUtils.isNotBlank(query.getMethod()), FeTenderProjectPO::getMethod, query.getMethod())
                .eq(StringUtils.isNotBlank(query.getStatus()), FeTenderProjectPO::getStatus, query.getStatus())
                .eq(StringUtils.isNotBlank(query.getOrgId()), FeTenderProjectPO::getOrgId, query.getOrgId())
                .eq(query.getPlanYear() != null, FeTenderProjectPO::getPlanYear, query.getPlanYear())
                .and(StringUtils.isNotBlank(query.getKeyword()), w -> w
                        .like(FeTenderProjectPO::getCode, query.getKeyword())
                        .or().like(FeTenderProjectPO::getName, query.getKeyword()));
        return wrapper;
    }
}