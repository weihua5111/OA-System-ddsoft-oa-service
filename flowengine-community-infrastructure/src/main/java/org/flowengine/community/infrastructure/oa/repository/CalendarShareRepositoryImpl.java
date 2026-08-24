package org.flowengine.community.infrastructure.oa.repository;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.community.domain.repository.oa.CalendarShareRepository;
import org.flowengine.community.domain.model.oa.calendar.CalendarShare;
import org.flowengine.community.infrastructure.oa.persistence.CalendarSharePO;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * 日历分享仓储实现
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Repository
@RequiredArgsConstructor
public class CalendarShareRepositoryImpl implements CalendarShareRepository {

    private final BaseMapper<CalendarSharePO> shareMapper;

    @Override
    public Optional<CalendarShare> findById(String id) {
        CalendarSharePO po = shareMapper.selectById(id);
        return Optional.ofNullable(po).map(this::toDomain);
    }

    @Override
    public List<CalendarShare> findByOwnerId(String ownerId) {
        var wrapper = new LambdaQueryWrapper<CalendarSharePO>()
            .eq(CalendarSharePO::getOwnerId, ownerId != null ? Long.valueOf(ownerId) : null)
            .orderByDesc(CalendarSharePO::getShareTime);
        return shareMapper.selectList(wrapper).stream()
            .map(this::toDomain)
            .collect(Collectors.toList());
    }

    @Override
    public List<CalendarShare> findByTargetIdAndType(String targetId, String shareType) {
        var wrapper = new LambdaQueryWrapper<CalendarSharePO>()
            .eq(CalendarSharePO::getTargetId, targetId != null ? Long.valueOf(targetId) : null)
            .eq(CalendarSharePO::getShareType, shareType)
            .orderByDesc(CalendarSharePO::getShareTime);
        return shareMapper.selectList(wrapper).stream()
            .map(this::toDomain)
            .collect(Collectors.toList());
    }

    @Override
    public List<CalendarShare> findSharedToUser(String userId) {
        var wrapper = new LambdaQueryWrapper<CalendarSharePO>()
            .eq(CalendarSharePO::getTargetId, userId != null ? Long.valueOf(userId) : null)
            .orderByDesc(CalendarSharePO::getShareTime);
        return shareMapper.selectList(wrapper).stream()
            .map(this::toDomain)
            .collect(Collectors.toList());
    }

    @Override
    public Optional<CalendarShare> findByCalendarAndTarget(String calendarId, String targetId, String shareType) {
        var wrapper = new LambdaQueryWrapper<CalendarSharePO>()
            .eq(CalendarSharePO::getCalendarId, calendarId != null ? Long.valueOf(calendarId) : null)
            .eq(CalendarSharePO::getTargetId, targetId != null ? Long.valueOf(targetId) : null)
            .eq(CalendarSharePO::getShareType, shareType);
        CalendarSharePO po = shareMapper.selectOne(wrapper);
        return Optional.ofNullable(po).map(this::toDomain);
    }

    @Override
    public CalendarShare save(CalendarShare share) {
        CalendarSharePO po = toPO(share);
        if (share.getId() == null) {
            shareMapper.insert(po);
        } else {
            shareMapper.updateById(po);
        }
        return toDomain(po);
    }

    @Override
    public void deleteById(String id) {
        shareMapper.deleteById(id);
    }

    @Override
    public int deleteByCalendarId(String calendarId) {
        var wrapper = new LambdaQueryWrapper<CalendarSharePO>()
            .eq(CalendarSharePO::getCalendarId, calendarId != null ? Long.valueOf(calendarId) : null);
        return shareMapper.delete(wrapper);
    }

    @Override
    public int deleteByOwnerAndTarget(String ownerId, String targetId, String shareType) {
        var wrapper = new LambdaQueryWrapper<CalendarSharePO>()
            .eq(CalendarSharePO::getOwnerId, ownerId != null ? Long.valueOf(ownerId) : null)
            .eq(CalendarSharePO::getTargetId, targetId != null ? Long.valueOf(targetId) : null)
            .eq(CalendarSharePO::getShareType, shareType);
        return shareMapper.delete(wrapper);
    }

    @Override
    public long countByCalendarId(String calendarId) {
        var wrapper = new LambdaQueryWrapper<CalendarSharePO>()
            .eq(CalendarSharePO::getCalendarId, calendarId != null ? Long.valueOf(calendarId) : null);
        return shareMapper.selectCount(wrapper);
    }

    @Override
    public long countSharedToUser(String userId) {
        var wrapper = new LambdaQueryWrapper<CalendarSharePO>()
            .eq(CalendarSharePO::getTargetId, userId != null ? Long.valueOf(userId) : null);
        return shareMapper.selectCount(wrapper);
    }

    private CalendarShare toDomain(CalendarSharePO po) {
        CalendarShare share = new CalendarShare();
        share.setId(po.getId());
        share.setCalendarId(po.getCalendarId());
        share.setOwnerId(po.getOwnerId());
        share.setTargetId(po.getTargetId());
        share.setShareType(po.getShareType());
        share.setShareLevel(po.getShareLevel());
        share.setMemo(po.getMemo());
        share.setShareTime(po.getShareTime());
        share.setCreateBy(po.getCreateBy());
        share.setCreateTime(po.getCreateTime());
        share.setUpdateBy(po.getUpdateBy());
        share.setUpdateTime(po.getUpdateTime());
        share.setDelFlag(po.getDelFlag());
        return share;
    }

    private CalendarSharePO toPO(CalendarShare share) {
        CalendarSharePO po = new CalendarSharePO();
        if (share.getId() != null) {
            po.setId(share.getId());
        }
        po.setCalendarId(share.getCalendarId());
        po.setOwnerId(share.getOwnerId());
        po.setTargetId(share.getTargetId());
        po.setShareType(share.getShareType());
        po.setShareLevel(share.getShareLevel());
        po.setMemo(share.getMemo());
        po.setShareTime(share.getShareTime());
        po.setCreateBy(share.getCreateBy());
        po.setCreateTime(share.getCreateTime());
        po.setUpdateBy(share.getUpdateBy());
        po.setUpdateTime(share.getUpdateTime());
        po.setDelFlag(share.getDelFlag());
        return po;
    }
}
