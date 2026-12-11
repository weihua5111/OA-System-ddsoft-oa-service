package org.flowengine.infrastructure.im.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.im.domain.model.aggregate.ImAutoReplySetting;
import org.flowengine.im.domain.repository.ImAutoReplyRepository;
import org.flowengine.infrastructure.im.mapper.ImAutoReplySettingMapper;
import org.flowengine.infrastructure.im.po.ImAutoReplySettingPO;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * IM 自动回复仓储（PostgreSQL / MyBatis → im_auto_reply_setting）
 */
@Slf4j
@Repository
@RequiredArgsConstructor
public class ImAutoReplyRepositoryImpl implements ImAutoReplyRepository {

    private final ImAutoReplySettingMapper mapper;

    @Override
    public List<ImAutoReplySetting> findByCreatorAndIsOpen(String creator) {
        if (creator == null) return Collections.emptyList();
        return mapper.selectList(new LambdaQueryWrapper<ImAutoReplySettingPO>()
                        .eq(ImAutoReplySettingPO::getCreateBy, creator)
                        .eq(ImAutoReplySettingPO::getIsOpen, 1)
                        .eq(ImAutoReplySettingPO::getDelFlag, 0)
                        .orderByDesc(ImAutoReplySettingPO::getPriority))
                .stream().map(this::toDomain).collect(Collectors.toList());
    }

    /**
     * 20261212 R6-7：自 ImAutoReplyApplicationService.loadRules 原样平移的查询。
     * 与 findByCreatorAndIsOpen 口径刻意不同：不过滤 del_flag、priority 升序，
     * 匹配服务按列表顺序取首个命中，两者不可互换。
     */
    @Override
    public List<ImAutoReplySetting> findOpenByCreatorOrderByPriorityAsc(String creator) {
        return mapper.selectList(new LambdaQueryWrapper<ImAutoReplySettingPO>()
                        .eq(ImAutoReplySettingPO::getCreateBy, creator)
                        .eq(ImAutoReplySettingPO::getIsOpen, 1)
                        .orderByAsc(ImAutoReplySettingPO::getPriority))
                .stream().map(this::toDomain).collect(Collectors.toList());
    }

    @Override
    public Optional<ImAutoReplySetting> findById(String id) {
        Long key = parseId(id);
        if (key == null) return Optional.empty();
        ImAutoReplySettingPO po = mapper.selectById(key);
        if (po == null || (po.getDelFlag() != null && po.getDelFlag() != 0)) {
            return Optional.empty();
        }
        return Optional.of(toDomain(po));
    }

    @Override
    public ImAutoReplySetting save(ImAutoReplySetting setting) {
        ImAutoReplySettingPO po = toPo(setting);
        if (po.getId() == null) {
            po.setId(System.currentTimeMillis());
            setting.setId(String.valueOf(po.getId()));
        }
        if (po.getCreateTime() == null) {
            po.setCreateTime(LocalDateTime.now());
        }
        if (po.getDelFlag() == null) {
            po.setDelFlag(0);
        }
        if (po.getIsOpen() == null) {
            po.setIsOpen(1);
        }
        if (po.getPriority() == null) {
            po.setPriority(0);
        }
        if (po.getReplyType() == null) {
            po.setReplyType("keyword");
        }
        if (po.getKeywordLogic() == null) {
            po.setKeywordLogic("or");
        }
        if (po.getMatchMode() == null) {
            po.setMatchMode("fuzzy");
        }
        mapper.insert(po);
        log.debug("[AutoReply] 保存自动回复设置: id={}", setting.getId());
        return setting;
    }

    @Override
    public ImAutoReplySetting update(ImAutoReplySetting setting) {
        ImAutoReplySettingPO po = toPo(setting);
        po.setUpdateTime(LocalDateTime.now());
        mapper.updateById(po);
        return setting;
    }

    @Override
    public void deleteById(String id) {
        Long key = parseId(id);
        if (key == null) return;
        ImAutoReplySettingPO po = mapper.selectById(key);
        if (po != null) {
            po.setDelFlag(1);
            po.setUpdateTime(LocalDateTime.now());
            mapper.updateById(po);
        }
    }

    private ImAutoReplySetting toDomain(ImAutoReplySettingPO po) {
        ImAutoReplySetting s = new ImAutoReplySetting();
        s.setId(po.getId() != null ? String.valueOf(po.getId()) : null);
        s.setReplyType(po.getReplyType());
        s.setKeyword(po.getKeyword());
        s.setKeywordLogic(po.getKeywordLogic());
        s.setReplyContent(po.getReplyContent());
        s.setReplyType2(po.getReplyType2());
        s.setReplyContent2(po.getReplyContent2());
        s.setReplyType3(po.getReplyType3());
        s.setReplyContent3(po.getReplyContent3());
        s.setPriority(po.getPriority());
        s.setIsOpen(po.getIsOpen());
        s.setMatchMode(po.getMatchMode());
        s.setBeginTime(po.getBeginTime());
        s.setEndTime(po.getEndTime());
        s.setCreateBy(po.getCreateBy());
        s.setCreateTime(po.getCreateTime());
        s.setUpdateBy(po.getUpdateBy());
        s.setUpdateTime(po.getUpdateTime());
        s.setDelFlag(po.getDelFlag());
        return s;
    }

    private ImAutoReplySettingPO toPo(ImAutoReplySetting s) {
        ImAutoReplySettingPO po = new ImAutoReplySettingPO();
        po.setId(parseId(s.getId()));
        po.setReplyType(s.getReplyType());
        po.setKeyword(s.getKeyword());
        po.setKeywordLogic(s.getKeywordLogic());
        po.setReplyContent(s.getReplyContent());
        po.setReplyType2(s.getReplyType2());
        po.setReplyContent2(s.getReplyContent2());
        po.setReplyType3(s.getReplyType3());
        po.setReplyContent3(s.getReplyContent3());
        po.setPriority(s.getPriority());
        po.setIsOpen(s.getIsOpen());
        po.setMatchMode(s.getMatchMode());
        po.setBeginTime(s.getBeginTime());
        po.setEndTime(s.getEndTime());
        po.setCreateBy(s.getCreateBy());
        po.setCreateTime(s.getCreateTime());
        po.setUpdateBy(s.getUpdateBy());
        po.setUpdateTime(s.getUpdateTime());
        po.setDelFlag(s.getDelFlag());
        return po;
    }

    private static Long parseId(String id) {
        if (id == null || id.isBlank()) return null;
        try {
            return Long.parseLong(id.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
