package org.flowengine.partner.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.support.SFunction;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerMessage;
import org.flowengine.partner.domain.query.FePartnerMessageQuery;
import org.flowengine.partner.domain.repository.FePartnerMessageRepository;
import org.flowengine.partner.infrastructure.persistence.FePartnerMessagePO;
import org.flowengine.partner.infrastructure.persistence.converter.FePartnerMessageConverter;
import org.flowengine.partner.infrastructure.persistence.mapper.FePartnerMessageMapper;
import org.flowengine.partner.infrastructure.repository.support.PartnerSortSupport;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.Map;

/**
 * 站内信仓储实现（LambdaQueryWrapper，零 XML、零裸 SQL；逻辑删显式 del_flag）。
 * 20261116-chenweihua：只追加不修改、已读态只翻转不删除 ⇒ 无 insert/update/delete。
 * 默认序 read ASC（未读优先）→ createdAt DESC → id ASC（demo messagesOf）；白名单 sort 经 PartnerSortSupport 覆盖默认序。
 * markRead/markAllRead 用 LambdaUpdateWrapper 只翻转 read=false 的未删除行（无 version，不做乐观锁）。
 */
@RequiredArgsConstructor
@Repository
public class FePartnerMessageRepositoryImpl implements FePartnerMessageRepository {

    private final FePartnerMessageMapper mapper;

    private static final String NOT_DELETED = "0";

    private static final Map<String, SFunction<FePartnerMessagePO, ?>> SORT_WHITELIST = Map.ofEntries(
            Map.entry("category", FePartnerMessagePO::getCategory),
            Map.entry("level", FePartnerMessagePO::getLevel),
            Map.entry("createdAt", FePartnerMessagePO::getCreatedAt),
            Map.entry("read", FePartnerMessagePO::getRead),
            Map.entry("createTime", FePartnerMessagePO::getCreateTime)
    );

    @Override
    public PageResult<FePartnerMessage> selectPage(int pageNum, int pageSize, FePartnerMessageQuery query) {
        boolean hasKeyword = query.getKeyword() != null && !query.getKeyword().isBlank();
        String keyword = hasKeyword ? query.getKeyword().trim() : null;
        boolean onlyUnread = Boolean.TRUE.equals(query.getOnlyUnread());
        LambdaQueryWrapper<FePartnerMessagePO> wrapper = new LambdaQueryWrapper<FePartnerMessagePO>()
                .eq(FePartnerMessagePO::getDelFlag, NOT_DELETED)
                .eq(query.getCategory() != null && !query.getCategory().isBlank(), FePartnerMessagePO::getCategory, query.getCategory())
                .eq(onlyUnread, FePartnerMessagePO::getRead, false)
                .and(hasKeyword, w -> w.like(FePartnerMessagePO::getTitle, keyword)
                        .or().like(FePartnerMessagePO::getContent, keyword));
        String sort = query.getSort();
        boolean validSort = sort != null && !sort.isBlank() && SORT_WHITELIST.containsKey(sort);
        if (validSort) {
            PartnerSortSupport.apply(wrapper, sort, query.getOrderDirection(), SORT_WHITELIST,
                    FePartnerMessagePO::getId, FePartnerMessagePO::getCreatedAt);
        } else {
            // 默认序：未读优先（read=false 排前）→ 创建日期倒序 → 主键升序（翻页不重不漏）
            wrapper.orderByAsc(FePartnerMessagePO::getRead)
                    .orderByDesc(FePartnerMessagePO::getCreatedAt)
                    .orderByAsc(FePartnerMessagePO::getId);
        }
        Page<FePartnerMessagePO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FePartnerMessageConverter::toDomain).toList(),
                poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public int markRead(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<FePartnerMessagePO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(FePartnerMessagePO::getId, ids)
                .eq(FePartnerMessagePO::getRead, false)
                .eq(FePartnerMessagePO::getDelFlag, NOT_DELETED)
                .set(FePartnerMessagePO::getRead, true)
                .set(FePartnerMessagePO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public int markAllRead(Long partnerId) {
        LambdaUpdateWrapper<FePartnerMessagePO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(FePartnerMessagePO::getRead, false)
                .eq(FePartnerMessagePO::getDelFlag, NOT_DELETED)
                .eq(partnerId != null, FePartnerMessagePO::getPartnerId, partnerId)
                .set(FePartnerMessagePO::getRead, true)
                .set(FePartnerMessagePO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }
}
