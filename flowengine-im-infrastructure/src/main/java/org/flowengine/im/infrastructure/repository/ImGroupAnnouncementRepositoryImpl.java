package org.flowengine.im.infrastructure.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.im.domain.model.entity.ImGroupAnnouncement;
import org.flowengine.im.domain.repository.ImGroupAnnouncementRepository;
import org.flowengine.im.infrastructure.mapper.ImGroupAnnouncementMapper;
import org.flowengine.im.infrastructure.persistence.converter.ImGroupAnnouncementConverter;
import org.flowengine.im.infrastructure.persistence.po.ImGroupAnnouncementPO;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 群公告仓储实现（M4 im I1 批：实体注解剥离后 BaseMapper 挂 PO，出入经转换器并回写主键）。
 */
@Repository
@RequiredArgsConstructor
public class ImGroupAnnouncementRepositoryImpl implements ImGroupAnnouncementRepository {

    private final ImGroupAnnouncementMapper mapper;

    @Override
    public void save(ImGroupAnnouncement announcement) {
        if (announcement.getId() == null) {
            ImGroupAnnouncementPO po = ImGroupAnnouncementConverter.toPO(announcement);
            mapper.insert(po);
            announcement.setId(po.getId());
        } else {
            mapper.updateById(ImGroupAnnouncementConverter.toPO(announcement));
        }
    }

    @Override
    public ImGroupAnnouncement findById(String id) {
        return ImGroupAnnouncementConverter.toDomain(mapper.selectById(id));
    }

    @Override
    public List<ImGroupAnnouncement> findByGroupId(String groupId) {
        return mapper.selectList(new LambdaQueryWrapper<ImGroupAnnouncementPO>()
            .eq(ImGroupAnnouncementPO::getGroupId, groupId)
            .eq(ImGroupAnnouncementPO::getDeleted, false)
            .orderByDesc(ImGroupAnnouncementPO::getPublishTime))
            .stream()
            .map(ImGroupAnnouncementConverter::toDomain)
            .collect(Collectors.toList());
    }

    @Override
    public void delete(String id) {
        ImGroupAnnouncement announcement = findById(id);
        if (announcement != null) {
            announcement.setDeleted(true);
            mapper.updateById(ImGroupAnnouncementConverter.toPO(announcement));
        }
    }
}
