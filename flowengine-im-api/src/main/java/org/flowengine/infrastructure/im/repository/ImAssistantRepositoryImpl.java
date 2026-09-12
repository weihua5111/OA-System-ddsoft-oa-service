package org.flowengine.infrastructure.im.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.im.domain.model.aggregate.ImAssistantSetting;
import org.flowengine.im.domain.repository.ImAssistantRepository;
import org.flowengine.infrastructure.im.mapper.ImAssistantMapper;
import org.flowengine.infrastructure.im.po.ImAssistantSettingPO;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * IM 助手配置仓储（PostgreSQL / MyBatis → im_assistant_setting）
 */
@Repository
@RequiredArgsConstructor
public class ImAssistantRepositoryImpl implements ImAssistantRepository {

    private final ImAssistantMapper mapper;

    @Override
    public List<ImAssistantSetting> findAll() {
        return mapper.selectList(new LambdaQueryWrapper<ImAssistantSettingPO>()
                        .eq(ImAssistantSettingPO::getDelFlag, 0)
                        .orderByDesc(ImAssistantSettingPO::getCreateTime))
                .stream().map(this::toDomain).collect(Collectors.toList());
    }

    @Override
    public List<ImAssistantSetting> findByIsOpen() {
        return mapper.selectList(new LambdaQueryWrapper<ImAssistantSettingPO>()
                        .eq(ImAssistantSettingPO::getDelFlag, 0)
                        .eq(ImAssistantSettingPO::getIsOpenColumn, "1")
                        .orderByDesc(ImAssistantSettingPO::getCreateTime))
                .stream().map(this::toDomain).collect(Collectors.toList());
    }

    @Override
    public ImAssistantSetting findById(String id) {
        if (id == null || id.isBlank()) return null;
        ImAssistantSettingPO po = mapper.selectById(id);
        if (po == null || (po.getDelFlag() != null && po.getDelFlag() != 0)) {
            return null;
        }
        return toDomain(po);
    }

    @Override
    public ImAssistantSetting save(ImAssistantSetting setting) {
        ImAssistantSettingPO po = toPo(setting);
        if (po.getImAssistantSettingId() == null || po.getImAssistantSettingId().isBlank()) {
            po.setImAssistantSettingId(UUID.randomUUID().toString().replace("-", ""));
            setting.setImAssistantSettingId(po.getImAssistantSettingId());
        }
        if (po.getCreateTime() == null) {
            po.setCreateTime(LocalDateTime.now());
        }
        if (po.getDelFlag() == null) {
            po.setDelFlag(0);
        }
        mapper.insert(po);
        return setting;
    }

    @Override
    public ImAssistantSetting update(ImAssistantSetting setting) {
        ImAssistantSettingPO po = toPo(setting);
        po.setUpdateTime(LocalDateTime.now());
        mapper.updateById(po);
        return setting;
    }

    @Override
    public void deleteById(String id) {
        if (id == null || id.isBlank()) return;
        ImAssistantSettingPO po = mapper.selectById(id);
        if (po != null) {
            po.setDelFlag(1);
            po.setUpdateTime(LocalDateTime.now());
            mapper.updateById(po);
        }
    }

    private ImAssistantSetting toDomain(ImAssistantSettingPO po) {
        if (po == null) return null;
        ImAssistantSetting s = new ImAssistantSetting();
        s.setImAssistantSettingId(po.getImAssistantSettingId());
        s.setName(po.getName());
        s.setBackgroundImageType(po.getBackgroundImageType());
        s.setBackgroundImage(po.getBackgroundImage());
        s.setBackgroundColour(po.getBackgroundColour());
        s.setLeftBubbleColour(po.getLeftBubbleColour());
        s.setLeftBubbleCharacters(po.getLeftBubbleCharacters());
        s.setRightBubbleColour(po.getRightBubbleColour());
        s.setRightBubbleCharacters(po.getRightBubbleCharacters());
        s.setLogoImageAddress(po.getLogoImageAddress());
        s.setRobotImageAddress(po.getRobotImageAddress());
        s.setReceptionList(po.getReceptionList());
        s.setHelp(po.getHelp());
        s.setSelectedApp(po.getSelectedApp());
        s.setSelectedAppName(po.getSelectedAppName());
        s.setOriginMarking(po.getOriginMarking());
        s.setIsOpenColumn(po.getIsOpenColumn());
        s.setColumnId(po.getColumnId());
        s.setIsHistory(po.getIsHistory());
        s.setIsNoLogin(po.getIsNoLogin());
        s.setCreateBy(po.getCreateBy());
        s.setCreateTime(po.getCreateTime());
        s.setUpdateBy(po.getUpdateBy());
        s.setUpdateTime(po.getUpdateTime());
        s.setDelFlag(po.getDelFlag());
        return s;
    }

    private ImAssistantSettingPO toPo(ImAssistantSetting s) {
        ImAssistantSettingPO po = new ImAssistantSettingPO();
        po.setImAssistantSettingId(s.getImAssistantSettingId());
        po.setName(s.getName());
        po.setBackgroundImageType(s.getBackgroundImageType());
        po.setBackgroundImage(s.getBackgroundImage());
        po.setBackgroundColour(s.getBackgroundColour());
        po.setLeftBubbleColour(s.getLeftBubbleColour());
        po.setLeftBubbleCharacters(s.getLeftBubbleCharacters());
        po.setRightBubbleColour(s.getRightBubbleColour());
        po.setRightBubbleCharacters(s.getRightBubbleCharacters());
        po.setLogoImageAddress(s.getLogoImageAddress());
        po.setRobotImageAddress(s.getRobotImageAddress());
        po.setReceptionList(s.getReceptionList());
        po.setHelp(s.getHelp());
        po.setSelectedApp(s.getSelectedApp());
        po.setSelectedAppName(s.getSelectedAppName());
        po.setOriginMarking(s.getOriginMarking());
        po.setIsOpenColumn(s.getIsOpenColumn());
        po.setColumnId(s.getColumnId());
        po.setIsHistory(s.getIsHistory());
        po.setIsNoLogin(s.getIsNoLogin());
        po.setCreateBy(s.getCreateBy());
        po.setCreateTime(s.getCreateTime());
        po.setUpdateBy(s.getUpdateBy());
        po.setUpdateTime(s.getUpdateTime());
        po.setDelFlag(s.getDelFlag());
        return po;
    }
}
