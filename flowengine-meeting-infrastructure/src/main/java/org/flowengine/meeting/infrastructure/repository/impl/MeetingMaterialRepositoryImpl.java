package org.flowengine.meeting.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.meeting.domain.model.meeting.entity.MeetingMaterial;
import org.flowengine.meeting.domain.model.meeting.repository.MeetingMaterialRepository;
import org.flowengine.meeting.infrastructure.mapper.MeetingMaterialMapper;
import org.flowengine.meeting.infrastructure.persistence.MeetingMaterialPO;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * MeetingMaterial 仓储实现。
 */
@Repository
@RequiredArgsConstructor
public class MeetingMaterialRepositoryImpl implements MeetingMaterialRepository {

    private final MeetingMaterialMapper mapper;

    @Override
    public MeetingMaterial save(MeetingMaterial entity) {
        MeetingMaterialPO po = toPO(entity);
        if (po.getId() == null) {
            mapper.insert(po);
        } else {
            mapper.updateById(po);
        }
        entity.setId(po.getId());
        return entity;
    }

    @Override
    public Optional<MeetingMaterial> findById(Long id) {
        return Optional.ofNullable(mapper.selectById(id)).map(this::toDomain);
    }

    @Override
    public List<MeetingMaterial> findByMeetingId(Long meetingId) {
        return mapper.selectList(new LambdaQueryWrapper<MeetingMaterialPO>()
                .eq(MeetingMaterialPO::getMeetingId, meetingId).eq(MeetingMaterialPO::getDelFlag, "0")
                .orderByDesc(MeetingMaterialPO::getUploadedAt)).stream().map(this::toDomain).toList();
    }

    @Override
    public void deleteById(Long id) {
        MeetingMaterialPO po = new MeetingMaterialPO();
        po.setId(id);
        po.setDelFlag("1");
        mapper.updateById(po);
    }

    @Override
    public long countByMeetingId(Long meetingId) {
        return mapper.selectCount(new LambdaQueryWrapper<MeetingMaterialPO>()
                .eq(MeetingMaterialPO::getMeetingId, meetingId).eq(MeetingMaterialPO::getDelFlag, "0"));
    }


    private MeetingMaterial toDomain(MeetingMaterialPO po) {
        MeetingMaterial meetingMaterial = new MeetingMaterial();
        meetingMaterial.setId(po.getId());
        meetingMaterial.setMeetingId(po.getMeetingId());
        meetingMaterial.setName(po.getName());
        meetingMaterial.setCategory(po.getCategory());
        meetingMaterial.setRole(po.getRole());
        meetingMaterial.setUploader(po.getUploader());
        meetingMaterial.setSize(po.getSize());
        meetingMaterial.setUploadedAt(po.getUploadedAt());
        meetingMaterial.setUrl(po.getUrl());
        meetingMaterial.setFileType(po.getFileType());
        meetingMaterial.setTenantId(po.getTenantId());
        meetingMaterial.setDelFlag(po.getDelFlag());
        meetingMaterial.setCreateBy(po.getCreateBy());
        meetingMaterial.setCreateTime(po.getCreateTime());
        meetingMaterial.setUpdateBy(po.getUpdateBy());
        meetingMaterial.setUpdateTime(po.getUpdateTime());
        return meetingMaterial;
    }

    private MeetingMaterialPO toPO(MeetingMaterial meetingMaterial) {
        MeetingMaterialPO po = new MeetingMaterialPO();
        po.setId(meetingMaterial.getId());
        po.setMeetingId(meetingMaterial.getMeetingId());
        po.setName(meetingMaterial.getName());
        po.setCategory(meetingMaterial.getCategory());
        po.setRole(meetingMaterial.getRole());
        po.setUploader(meetingMaterial.getUploader());
        po.setSize(meetingMaterial.getSize());
        po.setUploadedAt(meetingMaterial.getUploadedAt());
        po.setUrl(meetingMaterial.getUrl());
        po.setFileType(meetingMaterial.getFileType());
        po.setDelFlag(meetingMaterial.getDelFlag() == null ? "0" : meetingMaterial.getDelFlag());
        return po;
    }
}
