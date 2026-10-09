package org.flowengine.reservation.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.reservation.domain.entity.FeRsvPortalI18n;
import org.flowengine.reservation.domain.repository.FeRsvPortalI18nRepository;
import org.flowengine.reservation.infrastructure.mapper.FeRsvPortalI18nMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import org.flowengine.reservation.infrastructure.persistence.converter.FeRsvPortalI18nConverter;
import org.flowengine.reservation.infrastructure.persistence.FeRsvPortalI18nPO;

/**
 * 门户文案多语言仓储实现。
 * 20261007-chenweihua：本表全为标量列，BaseMapper 单表能力已覆盖，无手写 SQL。
 */
@RequiredArgsConstructor
@Repository
public class FeRsvPortalI18nRepositoryImpl implements FeRsvPortalI18nRepository {

    private final FeRsvPortalI18nMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    @Override
    public List<FeRsvPortalI18n> listByPortalId(Long portalId, String lang) {
        LambdaQueryWrapper<FeRsvPortalI18nPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvPortalI18nPO::getPortalId, portalId)
                .eq(FeRsvPortalI18nPO::getDelFlag, NOT_DELETED)
                .eq(StringUtils.isNotBlank(lang), FeRsvPortalI18nPO::getLang, lang)
                .orderByAsc(FeRsvPortalI18nPO::getLabelGroup, FeRsvPortalI18nPO::getLabelKey);
        return mapper.selectList(wrapper).stream().map(FeRsvPortalI18nConverter::toDomain).toList();
    }

    @Override
    public List<FeRsvPortalI18n> listByGroup(Long portalId, String lang, String labelGroup) {
        LambdaQueryWrapper<FeRsvPortalI18nPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvPortalI18nPO::getPortalId, portalId)
                .eq(FeRsvPortalI18nPO::getDelFlag, NOT_DELETED)
                .eq(FeRsvPortalI18nPO::getLang, lang)
                .eq(FeRsvPortalI18nPO::getLabelGroup, labelGroup)
                .orderByAsc(FeRsvPortalI18nPO::getLabelKey);
        return mapper.selectList(wrapper).stream().map(FeRsvPortalI18nConverter::toDomain).toList();
    }

    /**
     * 20261009-chenweihua：本方法原先自带 {@code @Transactional}，已按规范 §5.6 移除——
     * 事务边界只能由应用层 public 方法声明（调用方 {@code PortalApplicationService#saveCopy}
     * 已是 {@code @Transactional(rollbackFor = Exception.class)}）。仓储层重复声明属于
     * 越层设置事务边界，且会让「本方法能否独立成事务」变成实现细节，调用方无从判断。
     */
    @Override
    public int replaceByPortalIdAndLang(Long portalId, String lang, List<FeRsvPortalI18n> items) {
        // 软删而非物理删：审计要求能看到「这个键曾经配过什么」，
        // 且配置表数据量小，物理删省下的空间没有意义。
        // 刻意用 LambdaUpdateWrapper：LambdaQueryWrapper 是查询包装器，没有 set 方法。
        LambdaUpdateWrapper<FeRsvPortalI18nPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(FeRsvPortalI18nPO::getPortalId, portalId)
                .eq(FeRsvPortalI18nPO::getLang, lang)
                .eq(FeRsvPortalI18nPO::getDelFlag, NOT_DELETED)
                .set(FeRsvPortalI18nPO::getDelFlag, DELETED)
                .set(FeRsvPortalI18nPO::getUpdateTime, LocalDateTime.now());
        mapper.update(FeRsvPortalI18nConverter.toPO(null), wrapper);

        if (items == null || items.isEmpty()) {
            return 0;
        }
        for (FeRsvPortalI18n item : items) {
            item.setPortalId(portalId)
                    .setLang(lang)
                    .setDelFlag(NOT_DELETED)
                    .setCreateTime(LocalDateTime.now())
                    .setUpdateTime(LocalDateTime.now());
        }
        mapper.insert(items.stream().map(FeRsvPortalI18nConverter::toPO).toList());
        // 返回本次写入条数而非累加影响行数：调用方只用它判断「是否真的写进去了」，
        // 软删的条数与新写条数没有可比性，相加反而会让人误解为「删一条加一条都算变更」
        return items.size();
    }
}
