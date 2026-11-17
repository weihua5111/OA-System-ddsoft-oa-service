package org.flowengine.partner.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerIdentityRegister;
import org.flowengine.partner.domain.repository.FePartnerIdentityRegisterRepository;
import org.flowengine.partner.infrastructure.persistence.FePartnerIdentityRegisterPO;
import org.flowengine.partner.infrastructure.persistence.converter.FePartnerIdentityRegisterConverter;
import org.flowengine.partner.infrastructure.persistence.mapper.FePartnerIdentityRegisterMapper;
import org.flowengine.partner.infrastructure.repository.support.PartnerSortSupport;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.Map;

/**
 * 门户注册申请仓储实现（LambdaQueryWrapper，零 XML、零裸 SQL；逻辑删显式 del_flag）。
 * 20261116-chenweihua：注册前主体数据无 partnerId；selectPage 按 status 过滤（非空时），
 * 供注册进度/审核列表读面。
 */
@RequiredArgsConstructor
@Repository
public class FePartnerIdentityRegisterRepositoryImpl implements FePartnerIdentityRegisterRepository {

    private final FePartnerIdentityRegisterMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    private static final Map<String, SFunction<FePartnerIdentityRegisterPO, ?>> SORT_WHITELIST = Map.ofEntries(
            Map.entry("submittedAt", FePartnerIdentityRegisterPO::getSubmittedAt),
            Map.entry("decidedAt", FePartnerIdentityRegisterPO::getDecidedAt),
            Map.entry("status", FePartnerIdentityRegisterPO::getStatus),
            Map.entry("role", FePartnerIdentityRegisterPO::getRole),
            Map.entry("createTime", FePartnerIdentityRegisterPO::getCreateTime)
    );

    @Override
    public PageResult<FePartnerIdentityRegister> selectPage(int pageNum, int pageSize, String status) {
        LambdaQueryWrapper<FePartnerIdentityRegisterPO> wrapper = new LambdaQueryWrapper<FePartnerIdentityRegisterPO>()
                .eq(FePartnerIdentityRegisterPO::getDelFlag, NOT_DELETED)
                .eq(status != null && !status.isBlank(), FePartnerIdentityRegisterPO::getStatus, status);
        PartnerSortSupport.apply(wrapper, null, null, SORT_WHITELIST,
                FePartnerIdentityRegisterPO::getId, FePartnerIdentityRegisterPO::getCreateTime);
        Page<FePartnerIdentityRegisterPO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FePartnerIdentityRegisterConverter::toDomain).toList(),
                poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public FePartnerIdentityRegister selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FePartnerIdentityRegisterPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FePartnerIdentityRegisterPO::getId, id)
                .eq(FePartnerIdentityRegisterPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FePartnerIdentityRegisterConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public Long insert(FePartnerIdentityRegister entity) {
        FePartnerIdentityRegisterPO po = FePartnerIdentityRegisterConverter.toPO(entity);
        mapper.insert(po);
        entity.setId(po.getId());
        return entity.getId();
    }

    @Override
    public int update(FePartnerIdentityRegister entity) {
        return mapper.updateById(FePartnerIdentityRegisterConverter.toPO(entity));
    }

    @Override
    public int deleteByIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<FePartnerIdentityRegisterPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(FePartnerIdentityRegisterPO::getId, ids)
                .eq(FePartnerIdentityRegisterPO::getDelFlag, NOT_DELETED)
                .set(FePartnerIdentityRegisterPO::getDelFlag, DELETED)
                .set(FePartnerIdentityRegisterPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }
}