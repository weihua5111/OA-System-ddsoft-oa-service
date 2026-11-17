package org.flowengine.partner.procurement.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.infrastructure.repository.support.PartnerSortSupport;
import org.flowengine.partner.procurement.domain.entity.FeTenderDocument;
import org.flowengine.partner.procurement.domain.query.FeTenderDocumentQuery;
import org.flowengine.partner.procurement.domain.repository.FeTenderDocumentRepository;
import org.flowengine.partner.procurement.infrastructure.persistence.FeTenderDocumentPO;
import org.flowengine.partner.procurement.infrastructure.persistence.converter.FeTenderDocumentConverter;
import org.flowengine.partner.procurement.infrastructure.persistence.mapper.FeTenderDocumentMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * 制度文件仓储实现（06 卷）。20261117-chenweihua：首页法律法规栏与制度页共用；零裸 SQL。
 */
@RequiredArgsConstructor
@Repository
public class FeTenderDocumentRepositoryImpl implements FeTenderDocumentRepository {

    private final FeTenderDocumentMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    private static final Map<String, SFunction<FeTenderDocumentPO, ?>> SORT_WHITELIST = Map.ofEntries(
            Map.entry("no", FeTenderDocumentPO::getNo),
            Map.entry("name", FeTenderDocumentPO::getName),
            Map.entry("effective", FeTenderDocumentPO::getEffective),
            Map.entry("createTime", FeTenderDocumentPO::getCreateTime)
    );

    @Override
    public FeTenderDocument selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FeTenderDocumentPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeTenderDocumentPO::getId, id).eq(FeTenderDocumentPO::getDelFlag, NOT_DELETED);
        return FeTenderDocumentConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public PageResult<FeTenderDocument> selectPage(int pageNum, int pageSize, FeTenderDocumentQuery query) {
        LambdaQueryWrapper<FeTenderDocumentPO> wrapper = buildWrapper(query);
        PartnerSortSupport.apply(wrapper, query == null ? null : query.getSort(),
                query == null ? null : query.getOrderDirection(), SORT_WHITELIST,
                FeTenderDocumentPO::getId, FeTenderDocumentPO::getCreateTime);
        Page<FeTenderDocumentPO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FeTenderDocumentConverter::toDomain).toList(),
                poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public List<FeTenderDocument> selectAll() {
        LambdaQueryWrapper<FeTenderDocumentPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeTenderDocumentPO::getDelFlag, NOT_DELETED).orderByAsc(FeTenderDocumentPO::getId);
        return mapper.selectList(wrapper).stream().map(FeTenderDocumentConverter::toDomain).toList();
    }

    @Override
    public int insert(FeTenderDocument entity) {
        FeTenderDocumentPO po = FeTenderDocumentConverter.toPO(entity);
        int rows = mapper.insert(po);
        entity.setId(po.getId());
        return rows;
    }

    @Override
    public int update(FeTenderDocument entity) {
        return mapper.updateById(FeTenderDocumentConverter.toPO(entity));
    }

    @Override
    public int deleteByIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<FeTenderDocumentPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(FeTenderDocumentPO::getId, ids).eq(FeTenderDocumentPO::getDelFlag, NOT_DELETED)
                .set(FeTenderDocumentPO::getDelFlag, DELETED)
                .set(FeTenderDocumentPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    private LambdaQueryWrapper<FeTenderDocumentPO> buildWrapper(FeTenderDocumentQuery query) {
        LambdaQueryWrapper<FeTenderDocumentPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeTenderDocumentPO::getDelFlag, NOT_DELETED);
        if (query == null) {
            return wrapper;
        }
        wrapper.and(StringUtils.isNotBlank(query.getKeyword()), w -> w
                .like(FeTenderDocumentPO::getNo, query.getKeyword())
                .or().like(FeTenderDocumentPO::getName, query.getKeyword()));
        return wrapper;
    }
}