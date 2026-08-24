package org.flowengine.im.domain.repository.impl;

import org.flowengine.im.domain.model.aggregate.ImAutoWelcomeLog;
import org.flowengine.im.domain.repository.ImAutoWelcomeLogRepository;
import org.flowengine.infrastructure.im.mapper.ImAutoWelcomeLogMapper;
import org.flowengine.infrastructure.im.po.ImAutoWelcomeLogPO;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * ImAutoWelcomeLogRepositoryImpl - Welcome Message Log Repository Implementation
 *
 * @author 陈伟华
 */
@Repository
public class ImAutoWelcomeLogRepositoryImpl implements ImAutoWelcomeLogRepository {

    private final ImAutoWelcomeLogMapper logMapper;

    public ImAutoWelcomeLogRepositoryImpl(ImAutoWelcomeLogMapper logMapper) {
        this.logMapper = logMapper;
    }

    @Override
    public ImAutoWelcomeLog save(ImAutoWelcomeLog log) {
        if (log.getCreateTime() == null) {
            log.setCreateTime(LocalDateTime.now());
        }
        logMapper.insert(toPO(log));
        return log;
    }

    @Override
    public Optional<ImAutoWelcomeLog> findById(Long logId) {
        ImAutoWelcomeLogPO po = logMapper.selectById(logId);
        return Optional.ofNullable(po).map(this::toDomain);
    }

    @Override
    public Long countByUserId(Long userId) {
        return logMapper.countByUserId(userId);
    }

    @Override
    public Long countByUserIdAndWelcomeId(Long userId, String welcomeId) {
        return logMapper.countByUserIdAndWelcomeId(userId, welcomeId);
    }

    @Override
    public List<ImAutoWelcomeLog> findByUserId(Long userId) {
        return logMapper.selectList(
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<ImAutoWelcomeLogPO>()
                        .eq(ImAutoWelcomeLogPO::getUserId, userId)
                        .orderByDesc(ImAutoWelcomeLogPO::getCreateTime)
        ).stream().map(this::toDomain).collect(Collectors.toList());
    }

    @Override
    public List<ImAutoWelcomeLog> findByGroupId(String groupId) {
        return logMapper.selectList(
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<ImAutoWelcomeLogPO>()
                        .eq(ImAutoWelcomeLogPO::getGroupId, groupId)
                        .orderByDesc(ImAutoWelcomeLogPO::getCreateTime)
        ).stream().map(this::toDomain).collect(Collectors.toList());
    }

    @Override
    public void markAsRead(Long logId) {
        ImAutoWelcomeLogPO po = new ImAutoWelcomeLogPO();
        po.setLogId(logId);
        po.setIsRead(true);
        po.setReadTime(LocalDateTime.now());
        logMapper.updateById(po);
    }

    private ImAutoWelcomeLog toDomain(ImAutoWelcomeLogPO po) {
        if (po == null) {
            return null;
        }
        ImAutoWelcomeLog log = new ImAutoWelcomeLog();
        log.setLogId(po.getLogId());
        log.setWelcomeId(po.getWelcomeId());
        log.setUserId(po.getUserId());
        log.setToUserId(po.getToUserId());
        log.setGroupId(po.getGroupId());
        log.setSessionId(po.getSessionId());
        log.setWelcomeContent(po.getWelcomeContent());
        log.setSendTime(po.getSendTime());
        log.setIsRead(po.getIsRead());
        log.setReadTime(po.getReadTime());
        log.setCreateTime(po.getCreateTime());
        return log;
    }

    private ImAutoWelcomeLogPO toPO(ImAutoWelcomeLog log) {
        ImAutoWelcomeLogPO po = new ImAutoWelcomeLogPO();
        po.setLogId(log.getLogId());
        po.setWelcomeId(log.getWelcomeId());
        po.setUserId(log.getUserId());
        po.setToUserId(log.getToUserId());
        po.setGroupId(log.getGroupId());
        po.setSessionId(log.getSessionId());
        po.setWelcomeContent(log.getWelcomeContent());
        po.setSendTime(log.getSendTime());
        po.setIsRead(log.getIsRead());
        po.setReadTime(log.getReadTime());
        po.setCreateTime(log.getCreateTime());
        return po;
    }
}
