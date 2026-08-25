package org.flowengine.portal.application;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import lombok.RequiredArgsConstructor;
import org.flowengine.portal.infrastructure.portal.mapper.PortalAnnouncementMapper;
import org.flowengine.portal.domain.model.entity.PortalAnnouncement;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class PortalAnnouncementApplicationService {

    private final PortalAnnouncementMapper announcementMapper;

    public List<PortalAnnouncement> list(Integer status) {
        LambdaQueryWrapper<PortalAnnouncement> w = Wrappers.lambdaQuery();
        if (status != null) {
            w.eq(PortalAnnouncement::getStatus, status);
        }
        w.orderByDesc(PortalAnnouncement::getSortOrder).orderByDesc(PortalAnnouncement::getPublishTime);
        return announcementMapper.selectList(w);
    }

    public PortalAnnouncement getById(Long id) {
        return announcementMapper.selectById(id);
    }

    @Transactional(rollbackFor = Exception.class)
    public Long save(PortalAnnouncement row, String userId) {
        LocalDateTime now = LocalDateTime.now();
        row.setCreateBy(userId);
        row.setCreateTime(now);
        row.setUpdateBy(userId);
        row.setUpdateTime(now);
        if (row.getDelFlag() == null) {
            row.setDelFlag("0");
        }
        announcementMapper.insert(row);
        return row.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public boolean update(PortalAnnouncement row, String userId) {
        PortalAnnouncement db = announcementMapper.selectById(row.getId());
        if (db == null) {
            return false;
        }
        row.setUpdateBy(userId);
        row.setUpdateTime(LocalDateTime.now());
        return announcementMapper.updateById(row) > 0;
    }

    @Transactional(rollbackFor = Exception.class)
    public boolean removeByIds(List<Long> ids) {
        return announcementMapper.deleteBatchIds(ids) > 0;
    }
}
