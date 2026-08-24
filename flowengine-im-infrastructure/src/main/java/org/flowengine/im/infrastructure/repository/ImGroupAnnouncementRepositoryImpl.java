package org.flowengine.im.infrastructure.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.im.domain.model.entity.ImGroupAnnouncement;
import org.flowengine.im.domain.repository.ImGroupAnnouncementRepository;
import org.flowengine.im.infrastructure.mapper.ImGroupAnnouncementMapper;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * 群公告Repository实现
 * @author 陈伟华
 */
@Repository
@RequiredArgsConstructor
public class ImGroupAnnouncementRepositoryImpl implements ImGroupAnnouncementRepository {

    private final ImGroupAnnouncementMapper mapper;

    @Override
    public void save(ImGroupAnnouncement announcement) {
        if (announcement.getId() == null) {
            mapper.insert(announcement);
        } else {
            mapper.updateById(announcement);
        }
    }

    @Override
    public ImGroupAnnouncement findById(String id) {
        return mapper.selectById(id);
    }

    @Override
    public List<ImGroupAnnouncement> findByGroupId(String groupId) {
        return mapper.selectList(new LambdaQueryWrapper<ImGroupAnnouncement>()
            .eq(ImGroupAnnouncement::getGroupId, groupId)
            .eq(ImGroupAnnouncement::getDeleted, false)
            .orderByDesc(ImGroupAnnouncement::getPublishTime));
    }

    @Override
    public void delete(String id) {
        ImGroupAnnouncement announcement = mapper.selectById(id);
        if (announcement != null) {
            announcement.setDeleted(true);
            mapper.updateById(announcement);
        }
    }
}
