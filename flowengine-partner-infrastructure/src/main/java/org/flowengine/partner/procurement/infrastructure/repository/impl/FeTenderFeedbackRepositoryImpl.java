package org.flowengine.partner.procurement.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.infrastructure.repository.support.PartnerSortSupport;
import org.flowengine.partner.procurement.domain.entity.FeTenderFeedback;
import org.flowengine.partner.procurement.domain.query.FeTenderFeedbackQuery;
import org.flowengine.partner.procurement.domain.repository.FeTenderFeedbackRepository;
import org.flowengine.partner.procurement.infrastructure.persistence.FeTenderFeedbackPO;
import org.flowengine.partner.procurement.infrastructure.persistence.converter.FeTenderFeedbackConverter;
import org.flowengine.partner.procurement.infrastructure.persistence.mapper.FeTenderFeedbackMapper;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Map;

/**
 * 投诉建议仓储实现（06 卷）。20261117-chenweihua：提交受理 + 列表；后台回复/推进预留 update（无 delete）；默认 at 倒序。
 */
@RequiredArgsConstructor
@Repository
public class FeTenderFeedbackRepositoryImpl implements FeTenderFeedbackRepository {

    private final FeTenderFeedbackMapper mapper;

    private static final String NOT_DELETED = "0";

    private static final Map<String, SFunction<FeTenderFeedbackPO, ?>> SORT_WHITELIST = Map.ofEntries(
            Map.entry("title", FeTenderFeedbackPO::getTitle),
            Map.entry("kind", FeTenderFeedbackPO::getKind),
            Map.entry("status", FeTenderFeedbackPO::getStatus),
            Map.entry("at", FeTenderFeedbackPO::getAt),
            Map.entry("createTime", FeTenderFeedbackPO::getCreateTime)
    );

    @Override
    public FeTenderFeedback selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FeTenderFeedbackPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeTenderFeedbackPO::getId, id).eq(FeTenderFeedbackPO::getDelFlag, NOT_DELETED);
        return FeTenderFeedbackConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public PageResult<FeTenderFeedback> selectPage(int pageNum, int pageSize, FeTenderFeedbackQuery query) {
        LambdaQueryWrapper<FeTenderFeedbackPO> wrapper = buildWrapper(query);
        PartnerSortSupport.apply(wrapper, query == null ? null : query.getSort(),
                query == null ? null : query.getOrderDirection(), SORT_WHITELIST,
                FeTenderFeedbackPO::getId, FeTenderFeedbackPO::getAt);
        Page<FeTenderFeedbackPO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FeTenderFeedbackConverter::toDomain).toList(),
                poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public List<FeTenderFeedback> selectAll() {
        LambdaQueryWrapper<FeTenderFeedbackPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeTenderFeedbackPO::getDelFlag, NOT_DELETED).orderByAsc(FeTenderFeedbackPO::getId);
        return mapper.selectList(wrapper).stream().map(FeTenderFeedbackConverter::toDomain).toList();
    }

    @Override
    public int insert(FeTenderFeedback entity) {
        FeTenderFeedbackPO po = FeTenderFeedbackConverter.toPO(entity);
        int rows = mapper.insert(po);
        entity.setId(po.getId());
        return rows;
    }

    @Override
    public int update(FeTenderFeedback entity) {
        return mapper.updateById(FeTenderFeedbackConverter.toPO(entity));
    }

    private LambdaQueryWrapper<FeTenderFeedbackPO> buildWrapper(FeTenderFeedbackQuery query) {
        LambdaQueryWrapper<FeTenderFeedbackPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeTenderFeedbackPO::getDelFlag, NOT_DELETED);
        if (query == null) {
            return wrapper;
        }
        wrapper.eq(StringUtils.isNotBlank(query.getKind()), FeTenderFeedbackPO::getKind, query.getKind())
                .eq(StringUtils.isNotBlank(query.getStatus()), FeTenderFeedbackPO::getStatus, query.getStatus())
                .and(StringUtils.isNotBlank(query.getKeyword()), w -> w
                        .like(FeTenderFeedbackPO::getTitle, query.getKeyword()));
        return wrapper;
    }
}