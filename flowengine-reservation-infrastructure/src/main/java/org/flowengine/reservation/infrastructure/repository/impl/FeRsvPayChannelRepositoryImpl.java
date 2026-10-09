package org.flowengine.reservation.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.reservation.domain.common.PageResult;
import org.flowengine.reservation.domain.entity.FeRsvPayChannel;
import org.flowengine.reservation.domain.repository.FeRsvPayChannelRepository;
import org.flowengine.reservation.infrastructure.mapper.FeRsvPayChannelMapper;
import org.springframework.stereotype.Repository;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.List;
import org.flowengine.reservation.infrastructure.persistence.FeRsvPayChannelPO;
import org.flowengine.reservation.infrastructure.persistence.converter.FeRsvPayChannelConverter;

/**
 * 支付渠道配置仓储实现。
 * 20261007-chenweihua：显式 del_flag 条件与显式逻辑删除，理由同维保计划仓储。
 */
@RequiredArgsConstructor
@Repository
public class FeRsvPayChannelRepositoryImpl implements FeRsvPayChannelRepository {

    private final FeRsvPayChannelMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";
    /** 启用 */
    private static final String ENABLED = "1";

    @Override
    public FeRsvPayChannel selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<FeRsvPayChannelPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvPayChannelPO::getId, id)
                .eq(FeRsvPayChannelPO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return FeRsvPayChannelConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public List<FeRsvPayChannel> listEnabled() {
        LambdaQueryWrapper<FeRsvPayChannelPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvPayChannelPO::getDelFlag, NOT_DELETED)
                .eq(FeRsvPayChannelPO::getEnabled, ENABLED)
                // 优先级升序 + id 次序：同优先级渠道的返回顺序必须稳定，
                // 否则前端渠道列表会随刷新自己跳位，用户会以为点错了
                .orderByAsc(FeRsvPayChannelPO::getPriority)
                .orderByAsc(FeRsvPayChannelPO::getId);
        return mapper.selectList(wrapper).stream().map(FeRsvPayChannelConverter::toDomain).toList();
    }

    @Override
    public List<FeRsvPayChannel> listEnabledByChannel(String channel) {
        if (!StringUtils.hasText(channel)) {
            return List.of();
        }
        LambdaQueryWrapper<FeRsvPayChannelPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvPayChannelPO::getDelFlag, NOT_DELETED)
                .eq(FeRsvPayChannelPO::getEnabled, ENABLED)
                .eq(FeRsvPayChannelPO::getChannel, channel)
                .orderByAsc(FeRsvPayChannelPO::getPriority)
                .orderByAsc(FeRsvPayChannelPO::getId);
        return mapper.selectList(wrapper).stream().map(FeRsvPayChannelConverter::toDomain).toList();
    }

    @Override
    public PageResult<FeRsvPayChannel> selectPage(int pageNum, int pageSize, String channel, String enabled, String keyword) {
        LambdaQueryWrapper<FeRsvPayChannelPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvPayChannelPO::getDelFlag, NOT_DELETED)
                .eq(StringUtils.hasText(channel), FeRsvPayChannelPO::getChannel, channel)
                .eq(StringUtils.hasText(enabled), FeRsvPayChannelPO::getEnabled, enabled)
                .like(StringUtils.hasText(keyword), FeRsvPayChannelPO::getName, keyword)
                .orderByDesc(FeRsvPayChannelPO::getCreateTime);
        Page<FeRsvPayChannelPO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(FeRsvPayChannelConverter::toDomain).toList(), poPage.getTotal(), pageNum, pageSize);
    }

    @Override
    public Long insert(FeRsvPayChannel channel) {
        FeRsvPayChannelPO _po = FeRsvPayChannelConverter.toPO(channel);
        mapper.insert(_po);
        channel.setId(_po.getId());
        return channel.getId();
    }

    @Override
    public int update(FeRsvPayChannel channel) {
        return mapper.updateById(FeRsvPayChannelConverter.toPO(channel));
    }

    @Override
    public int deleteById(Long id) {
        LambdaUpdateWrapper<FeRsvPayChannelPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(FeRsvPayChannelPO::getId, id)
                .eq(FeRsvPayChannelPO::getDelFlag, NOT_DELETED)
                .set(FeRsvPayChannelPO::getDelFlag, DELETED)
                .set(FeRsvPayChannelPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(FeRsvPayChannelConverter.toPO(null), wrapper);
    }
}
