package org.flowengine.meeting.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.json.utils.JsonUtils;
import org.flowengine.meeting.domain.model.meeting.entity.Minutes;
import org.flowengine.meeting.domain.model.meeting.repository.MinutesRepository;
import org.flowengine.meeting.infrastructure.mapper.MinutesMapper;
import org.flowengine.meeting.infrastructure.persistence.MinutesPO;
import org.springframework.stereotype.Repository;

import org.flowengine.meeting.domain.model.meeting.valueobject.MinutesFile;
import java.util.List;
import java.util.Optional;

/**
 * Minutes 仓储实现。
 */
@Repository
@RequiredArgsConstructor
public class MinutesRepositoryImpl implements MinutesRepository {

    private final MinutesMapper mapper;

    @Override
    public Minutes save(Minutes entity) {
        MinutesPO po = toPO(entity);
        if (po.getId() == null) {
            mapper.insert(po);
        } else {
            mapper.updateById(po);
        }
        entity.setId(po.getId());
        return entity;
    }

    @Override
    public Optional<Minutes> findByMeetingId(Long meetingId) {
        return Optional.ofNullable(mapper.selectOne(new LambdaQueryWrapper<MinutesPO>()
                .eq(MinutesPO::getMeetingId, meetingId).eq(MinutesPO::getDelFlag, "0")
                .last("LIMIT 1"))).map(this::toDomain);
    }


    private Minutes toDomain(MinutesPO po) {
        Minutes minutes = new Minutes();
        minutes.setId(po.getId());
        minutes.setMeetingId(po.getMeetingId());
        minutes.setContent(po.getContent());
        minutes.setAttachments(po.getAttachments() == null ? List.of() : JsonUtils.parseArray(po.getAttachments(), MinutesFile.class));
        minutes.setTenantId(po.getTenantId());
        minutes.setDelFlag(po.getDelFlag());
        minutes.setCreateBy(po.getCreateBy());
        minutes.setCreateTime(po.getCreateTime());
        minutes.setUpdateBy(po.getUpdateBy());
        minutes.setUpdateTime(po.getUpdateTime());
        return minutes;
    }

    private MinutesPO toPO(Minutes minutes) {
        MinutesPO po = new MinutesPO();
        po.setId(minutes.getId());
        po.setMeetingId(minutes.getMeetingId());
        po.setContent(minutes.getContent());
        po.setAttachments(JsonUtils.toJsonString(minutes.getAttachments()));
        po.setDelFlag(minutes.getDelFlag() == null ? "0" : minutes.getDelFlag());
        return po;
    }
}
