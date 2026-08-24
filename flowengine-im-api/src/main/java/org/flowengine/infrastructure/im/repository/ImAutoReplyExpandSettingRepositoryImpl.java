package org.flowengine.infrastructure.im.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.im.domain.model.aggregate.ImAutoReplyExpandSetting;
import org.flowengine.im.domain.repository.ImAutoReplyExpandSettingRepository;
import org.flowengine.infrastructure.im.mapper.ImAutoReplyExpandSettingMapper;
import org.flowengine.infrastructure.im.po.ImAutoReplyExpandSettingPO;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * ImAutoReplyExpandSettingRepositoryImpl - Auto Reply Expand Setting Repository Implementation
 *
 * @author ChenWeihua
 */
@Slf4j
@Repository
@RequiredArgsConstructor
public class ImAutoReplyExpandSettingRepositoryImpl implements ImAutoReplyExpandSettingRepository {

    private final ImAutoReplyExpandSettingMapper mapper;

    @Override
    public List<ImAutoReplyExpandSetting> findEnabledByAssistantId(String assistantId) {
        List<ImAutoReplyExpandSettingPO> poList = mapper.selectList(
            new LambdaQueryWrapper<ImAutoReplyExpandSettingPO>()
                .eq(ImAutoReplyExpandSettingPO::getAssistantId, assistantId)
                .eq(ImAutoReplyExpandSettingPO::getIsEnabled, true)
                .orderByDesc(ImAutoReplyExpandSettingPO::getPriority)
        );
        return poList.stream().map(this::toAggregate).collect(Collectors.toList());
    }

    @Override
    public List<ImAutoReplyExpandSetting> findAllEnabled() {
        List<ImAutoReplyExpandSettingPO> poList = mapper.selectList(
            new LambdaQueryWrapper<ImAutoReplyExpandSettingPO>()
                .eq(ImAutoReplyExpandSettingPO::getIsEnabled, true)
                .orderByDesc(ImAutoReplyExpandSettingPO::getPriority)
        );
        return poList.stream().map(this::toAggregate).collect(Collectors.toList());
    }

    @Override
    public Optional<ImAutoReplyExpandSetting> findById(String settingId) {
        ImAutoReplyExpandSettingPO po = mapper.selectById(settingId);
        return Optional.ofNullable(po).map(this::toAggregate);
    }

    @Override
    public List<ImAutoReplyExpandSetting> findByCreateBy(String createBy) {
        List<ImAutoReplyExpandSettingPO> poList = mapper.selectList(
            new LambdaQueryWrapper<ImAutoReplyExpandSettingPO>()
                .eq(ImAutoReplyExpandSettingPO::getCreateBy, createBy)
                .orderByDesc(ImAutoReplyExpandSettingPO::getPriority)
        );
        return poList.stream().map(this::toAggregate).collect(Collectors.toList());
    }

    @Override
    public List<ImAutoReplyExpandSetting> findAll() {
        List<ImAutoReplyExpandSettingPO> poList = mapper.selectList(
            new LambdaQueryWrapper<ImAutoReplyExpandSettingPO>()
                .orderByDesc(ImAutoReplyExpandSettingPO::getPriority)
        );
        return poList.stream().map(this::toAggregate).collect(Collectors.toList());
    }

    @Override
    public ImAutoReplyExpandSetting save(ImAutoReplyExpandSetting setting) {
        ImAutoReplyExpandSettingPO po = toPO(setting);
        mapper.insert(po);
        log.info("Auto reply expand setting saved, settingId={}", po.getSettingId());
        return toAggregate(po);
    }

    @Override
    public ImAutoReplyExpandSetting update(ImAutoReplyExpandSetting setting) {
        ImAutoReplyExpandSettingPO po = toPO(setting);
        mapper.updateById(po);
        log.info("Auto reply expand setting updated, settingId={}", po.getSettingId());
        return toAggregate(po);
    }

    @Override
    public void deleteById(String settingId) {
        mapper.deleteById(settingId);
        log.info("Auto reply expand setting deleted, settingId={}", settingId);
    }

    @Override
    public void incrementMatchCount(String settingId) {
        mapper.incrementMatchCount(settingId);
        log.debug("Match count incremented, settingId={}", settingId);
    }

    @Override
    public void enable(String settingId) {
        mapper.enable(settingId);
        log.info("Auto reply expand setting enabled, settingId={}", settingId);
    }

    @Override
    public void disable(String settingId) {
        mapper.disable(settingId);
        log.info("Auto reply expand setting disabled, settingId={}", settingId);
    }

    @Override
    public void updatePriority(String settingId, Integer priority) {
        mapper.updatePriority(settingId, priority);
        log.info("Auto reply expand setting priority updated, settingId={}, priority={}", settingId, priority);
    }

    private ImAutoReplyExpandSetting toAggregate(ImAutoReplyExpandSettingPO po) {
        if (po == null) {
            return null;
        }
        return new ImAutoReplyExpandSetting(
            po.getSettingId(),
            po.getSettingName(),
            po.getAssistantId(),
            po.getKeyword(),
            po.getKeywordType(),
            po.getReplyContent(),
            po.getReplyType(),
            po.getMediaUrl(),
            po.getPriority(),
            po.getMatchCount(),
            po.getIsEnabled(),
            po.getIsSystem(),
            po.getResponseDelay(),
            po.getCreateBy(),
            po.getCreateTime(),
            po.getUpdateBy(),
            po.getUpdateTime(),
            po.getDelFlag(),
            po.getRemark()
        );
    }

    private ImAutoReplyExpandSettingPO toPO(ImAutoReplyExpandSetting setting) {
        ImAutoReplyExpandSettingPO po = new ImAutoReplyExpandSettingPO();
        po.setSettingId(setting.getSettingId());
        po.setSettingName(setting.getSettingName());
        po.setAssistantId(setting.getAssistantId());
        po.setKeyword(setting.getKeyword());
        po.setKeywordType(setting.getKeywordType());
        po.setReplyContent(setting.getReplyContent());
        po.setReplyType(setting.getReplyType());
        po.setMediaUrl(setting.getMediaUrl());
        po.setPriority(setting.getPriority());
        po.setMatchCount(setting.getMatchCount());
        po.setIsEnabled(setting.getIsEnabled());
        po.setIsSystem(setting.getIsSystem());
        po.setResponseDelay(setting.getResponseDelay());
        po.setCreateBy(setting.getCreateBy());
        po.setCreateTime(setting.getCreateTime());
        po.setUpdateBy(setting.getUpdateBy());
        po.setUpdateTime(setting.getUpdateTime());
        po.setDelFlag(setting.getDelFlag());
        po.setRemark(setting.getRemark());
        return po;
    }
}
