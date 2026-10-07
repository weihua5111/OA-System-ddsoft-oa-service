package org.flowengine.reservation.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.reservation.domain.entity.FeRsvPayChannel;
import org.flowengine.reservation.domain.repository.FeRsvPayChannelRepository;
import org.flowengine.reservation.infrastructure.mapper.FeRsvPayChannelMapper;
import org.springframework.stereotype.Repository;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.List;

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
        LambdaQueryWrapper<FeRsvPayChannel> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvPayChannel::getId, id)
                .eq(FeRsvPayChannel::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return mapper.selectOne(wrapper);
    }

    @Override
    public List<FeRsvPayChannel> listEnabled() {
        LambdaQueryWrapper<FeRsvPayChannel> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvPayChannel::getDelFlag, NOT_DELETED)
                .eq(FeRsvPayChannel::getEnabled, ENABLED)
                // 优先级升序 + id 次序：同优先级渠道的返回顺序必须稳定，
                // 否则前端渠道列表会随刷新自己跳位，用户会以为点错了
                .orderByAsc(FeRsvPayChannel::getPriority)
                .orderByAsc(FeRsvPayChannel::getId);
        return mapper.selectList(wrapper);
    }

    @Override
    public List<FeRsvPayChannel> listEnabledByChannel(String channel) {
        if (!StringUtils.hasText(channel)) {
            return List.of();
        }
        LambdaQueryWrapper<FeRsvPayChannel> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvPayChannel::getDelFlag, NOT_DELETED)
                .eq(FeRsvPayChannel::getEnabled, ENABLED)
                .eq(FeRsvPayChannel::getChannel, channel)
                .orderByAsc(FeRsvPayChannel::getPriority)
                .orderByAsc(FeRsvPayChannel::getId);
        return mapper.selectList(wrapper);
    }

    @Override
    public IPage<FeRsvPayChannel> selectPage(IPage<FeRsvPayChannel> page, String channel, String enabled, String keyword) {
        LambdaQueryWrapper<FeRsvPayChannel> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FeRsvPayChannel::getDelFlag, NOT_DELETED)
                .eq(StringUtils.hasText(channel), FeRsvPayChannel::getChannel, channel)
                .eq(StringUtils.hasText(enabled), FeRsvPayChannel::getEnabled, enabled)
                .like(StringUtils.hasText(keyword), FeRsvPayChannel::getName, keyword)
                .orderByDesc(FeRsvPayChannel::getCreateTime);
        return mapper.selectPage(new Page<>(page.getCurrent(), page.getSize()), wrapper);
    }

    @Override
    public Long insert(FeRsvPayChannel channel) {
        mapper.insert(channel);
        return channel.getId();
    }

    @Override
    public int update(FeRsvPayChannel channel) {
        return mapper.updateById(channel);
    }

    @Override
    public int deleteById(Long id) {
        LambdaUpdateWrapper<FeRsvPayChannel> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(FeRsvPayChannel::getId, id)
                .eq(FeRsvPayChannel::getDelFlag, NOT_DELETED)
                .set(FeRsvPayChannel::getDelFlag, DELETED)
                .set(FeRsvPayChannel::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }
}
