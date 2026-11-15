package org.flowengine.partner.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerInvitation;
import org.flowengine.partner.domain.enums.PartnerInvitationStatusEnum;
import org.flowengine.partner.domain.query.FePartnerInvitationQuery;
import org.flowengine.partner.domain.repository.FePartnerInvitationRepository;
import org.flowengine.partner.infrastructure.mapper.FePartnerInvitationMapper;
import org.flowengine.partner.infrastructure.persistence.FePartnerInvitationPO;
import org.flowengine.partner.infrastructure.persistence.converter.FePartnerInvitationConverter;
import org.flowengine.partner.infrastructure.repository.support.PartnerSortSupport;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * 伙伴邀请仓储实现。
 * 20261115-chenweihua：显式 del_flag 条件（不加 @TableLogic）；无 deleteByIds ——
 * DELETE 的契约语义是取消（置 cancelled），不是逻辑删。
 * 列表收敛 inviter_id = scopeInviterId：null 时不收敛（超管 all）。
 */
@RequiredArgsConstructor
@Repository
public class FePartnerInvitationRepositoryImpl implements FePartnerInvitationRepository {

    private final FePartnerInvitationMapper mapper;

    private static final String NOT_DELETED = "0";

    private static final Map<String, SFunction<FePartnerInvitationPO, ?>> SORT_WHITELIST = Map.ofEntries(
            Map.entry("expireTime", FePartnerInvitationPO::getExpireTime),
            Map.entry("createTime", FePartnerInvitationPO::getCreateTime),
            Map.entry("partnerName", FePartnerInvitationPO::getPartnerName),
            Map.entry("inviteNo", FePartnerInvitationPO::getInviteNo)
    );

    @Override
    public FePartnerInvitation selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FePartnerInvitationPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FePartnerInvitationPO::getId, id)
                .eq(FePartnerInvitationPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FePartnerInvitationConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public FePartnerInvitation selectPendingByContact(String inviteeContact, String inviteePhone, LocalDateTime now) {
        boolean hasContact = StringUtils.isNotBlank(inviteeContact);
        boolean hasPhone = StringUtils.isNotBlank(inviteePhone);
        if (!hasContact && !hasPhone) {
            return null;
        }
        LocalDateTime baseline = now == null ? LocalDateTime.now() : now;
        LambdaQueryWrapper<FePartnerInvitationPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FePartnerInvitationPO::getStatus, PartnerInvitationStatusEnum.PENDING.getCode())
                .eq(FePartnerInvitationPO::getDelFlag, NOT_DELETED)
                .gt(FePartnerInvitationPO::getExpireTime, baseline)
                .and(w -> {
                    if (hasContact) {
                        w.eq(FePartnerInvitationPO::getInviteeContact, inviteeContact.trim());
                    }
                    if (hasPhone) {
                        if (hasContact) {
                            w.or();
                        }
                        w.eq(FePartnerInvitationPO::getInviteePhone, inviteePhone.trim());
                    }
                })
                .last("LIMIT 1");
        return FePartnerInvitationConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public PageResult<FePartnerInvitation> selectPage(int pageNum, int pageSize, FePartnerInvitationQuery query,
                                                      Long scopeInviterId) {
        LambdaQueryWrapper<FePartnerInvitationPO> wrapper = buildWrapper(query, scopeInviterId);
        PartnerSortSupport.apply(wrapper, query == null ? null : query.getSort(),
                query == null ? null : query.getOrderDirection(), SORT_WHITELIST,
                FePartnerInvitationPO::getId, FePartnerInvitationPO::getCreateTime);
        Page<FePartnerInvitationPO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FePartnerInvitationConverter::toDomain).toList(),
                poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public Long insert(FePartnerInvitation entity) {
        FePartnerInvitationPO po = FePartnerInvitationConverter.toPO(entity);
        mapper.insert(po);
        entity.setId(po.getId());
        return entity.getId();
    }

    @Override
    public int update(FePartnerInvitation entity) {
        return mapper.updateById(FePartnerInvitationConverter.toPO(entity));
    }

    private LambdaQueryWrapper<FePartnerInvitationPO> buildWrapper(FePartnerInvitationQuery query,
                                                                   Long scopeInviterId) {
        LambdaQueryWrapper<FePartnerInvitationPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FePartnerInvitationPO::getDelFlag, NOT_DELETED);
        wrapper.eq(scopeInviterId != null, FePartnerInvitationPO::getInviterId, scopeInviterId);
        if (query == null) {
            return wrapper;
        }
        wrapper.eq(StringUtils.isNotBlank(query.getStatus()), FePartnerInvitationPO::getStatus, query.getStatus())
                .eq(StringUtils.isNotBlank(query.getRoleType()), FePartnerInvitationPO::getRoleType, query.getRoleType())
                .and(StringUtils.isNotBlank(query.getKeyword()), w -> w
                        .like(FePartnerInvitationPO::getPartnerName, query.getKeyword())
                        .or().like(FePartnerInvitationPO::getInviteeContact, query.getKeyword())
                        .or().like(FePartnerInvitationPO::getInviteePhone, query.getKeyword())
                        .or().like(FePartnerInvitationPO::getInviteNo, query.getKeyword()));
        return wrapper;
    }
}