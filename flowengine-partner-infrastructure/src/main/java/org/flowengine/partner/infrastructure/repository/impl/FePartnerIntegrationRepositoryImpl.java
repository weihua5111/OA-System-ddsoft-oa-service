package org.flowengine.partner.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerIntegration;
import org.flowengine.partner.domain.query.FePartnerIntegrationQuery;
import org.flowengine.partner.domain.repository.FePartnerIntegrationRepository;
import org.flowengine.partner.infrastructure.persistence.FePartnerIntegrationPO;
import org.flowengine.partner.infrastructure.persistence.converter.FePartnerIntegrationConverter;
import org.flowengine.partner.infrastructure.persistence.mapper.FePartnerIntegrationMapper;
import org.flowengine.partner.infrastructure.repository.support.PartnerSortSupport;
import org.springframework.stereotype.Repository;

import java.util.Map;

/**
 * 外部集成仓储实现（LambdaQueryWrapper，零 XML、零裸 SQL；逻辑删显式 del_flag）。
 * 20261116-chenweihua：仅 list+sync ⇒ 无 insert/delete；sync 累加经 update（无 version，不做乐观锁）。
 * 默认序 createTime DESC → id ASC（种子 createTime 相等即 id 升序＝种子序）；status 过滤按 nominal 列（输出派生由服务层负责）。
 */
@RequiredArgsConstructor
@Repository
public class FePartnerIntegrationRepositoryImpl implements FePartnerIntegrationRepository {

    private final FePartnerIntegrationMapper mapper;

    private static final String NOT_DELETED = "0";

    private static final Map<String, SFunction<FePartnerIntegrationPO, ?>> SORT_WHITELIST = Map.ofEntries(
            Map.entry("kind", FePartnerIntegrationPO::getKind),
            Map.entry("name", FePartnerIntegrationPO::getName),
            Map.entry("status", FePartnerIntegrationPO::getStatus),
            Map.entry("syncCount", FePartnerIntegrationPO::getSyncCount),
            Map.entry("failCount", FePartnerIntegrationPO::getFailCount),
            Map.entry("createTime", FePartnerIntegrationPO::getCreateTime)
    );

    @Override
    public PageResult<FePartnerIntegration> selectPage(int pageNum, int pageSize, FePartnerIntegrationQuery query) {
        boolean hasKeyword = query.getKeyword() != null && !query.getKeyword().isBlank();
        String keyword = hasKeyword ? query.getKeyword().trim() : null;
        LambdaQueryWrapper<FePartnerIntegrationPO> wrapper = new LambdaQueryWrapper<FePartnerIntegrationPO>()
                .eq(FePartnerIntegrationPO::getDelFlag, NOT_DELETED)
                .eq(query.getKind() != null && !query.getKind().isBlank(), FePartnerIntegrationPO::getKind, query.getKind())
                .eq(query.getStatus() != null && !query.getStatus().isBlank(), FePartnerIntegrationPO::getStatus, query.getStatus())
                .and(hasKeyword, w -> w.like(FePartnerIntegrationPO::getName, keyword)
                        .or().like(FePartnerIntegrationPO::getEndpoint, keyword)
                        .or().like(FePartnerIntegrationPO::getOwner, keyword));
        PartnerSortSupport.apply(wrapper, query.getSort(), query.getOrderDirection(), SORT_WHITELIST,
                FePartnerIntegrationPO::getId, FePartnerIntegrationPO::getCreateTime);
        Page<FePartnerIntegrationPO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FePartnerIntegrationConverter::toDomain).toList(),
                poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public FePartnerIntegration selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FePartnerIntegrationPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FePartnerIntegrationPO::getId, id)
                .eq(FePartnerIntegrationPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FePartnerIntegrationConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public int update(FePartnerIntegration entity) {
        return mapper.updateById(FePartnerIntegrationConverter.toPO(entity));
    }
}
