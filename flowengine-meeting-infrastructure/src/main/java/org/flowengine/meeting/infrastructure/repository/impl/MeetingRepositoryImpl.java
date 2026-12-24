package org.flowengine.meeting.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.json.utils.JsonUtils;
import org.flowengine.domain.model.common.PageResult;
import org.flowengine.meeting.domain.model.meeting.entity.Meeting;
import org.flowengine.meeting.domain.model.meeting.query.MeetingQuery;
import org.flowengine.meeting.domain.model.meeting.repository.MeetingRepository;
import org.flowengine.meeting.infrastructure.mapper.MeetingMapper;
import org.flowengine.meeting.infrastructure.persistence.MeetingPO;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * 会议仓储实现。统计聚合一次取回全量在内存过滤，禁逐状态 count。
 */
@Repository
@RequiredArgsConstructor
public class MeetingRepositoryImpl implements MeetingRepository {

    private final MeetingMapper mapper;

    @Override
    public Meeting save(Meeting meeting) {
        MeetingPO po = toPO(meeting);
        if (po.getId() == null) {
            mapper.insert(po);
        } else {
            mapper.updateById(po);
        }
        meeting.setId(po.getId());
        return meeting;
    }

    @Override
    public Optional<Meeting> findById(Long id) {
        return Optional.ofNullable(mapper.selectById(id)).map(this::toDomain);
    }

    @Override
    public List<Meeting> findByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        return mapper.selectBatchIds(ids).stream().map(this::toDomain).toList();
    }

    @Override
    public PageResult<Meeting> selectPage(int pageNum, int pageSize, MeetingQuery query) {
        LambdaQueryWrapper<MeetingPO> w = new LambdaQueryWrapper<MeetingPO>()
                .eq(MeetingPO::getDelFlag, "0");
        if (query.status() != null && !query.status().isBlank()) {
            w.eq(MeetingPO::getStatus, query.status());
        }
        if (query.type() != null && !query.type().isBlank()) {
            w.eq(MeetingPO::getType, query.type());
        }
        if (query.keyword() != null && !query.keyword().isBlank()) {
            w.like(MeetingPO::getTitle, query.keyword());
        }
        if (query.host() != null && !query.host().isBlank()) {
            w.like(MeetingPO::getHost, query.host());
        }
        if (query.hostUserId() != null) {
            w.eq(MeetingPO::getCreateBy, String.valueOf(query.hostUserId()));
        }
        if (query.dateFrom() != null) {
            w.ge(MeetingPO::getUseDate, query.dateFrom());
        }
        if (query.dateTo() != null) {
            w.le(MeetingPO::getUseDate, query.dateTo());
        }
        w.orderByDesc(MeetingPO::getUseDate, MeetingPO::getStartTime);
        IPage<MeetingPO> page = mapper.selectPage(new Page<>(pageNum, pageSize), w);
        return PageResult.of(page.getRecords().stream().map(this::toDomain).toList(),
                page.getTotal(), pageNum, pageSize);
    }

    @Override
    public List<Meeting> findAllForStatistics() {
        return mapper.selectList(new LambdaQueryWrapper<MeetingPO>().eq(MeetingPO::getDelFlag, "0"))
                .stream().map(this::toDomain).toList();
    }

    @Override
    public boolean existsByCode(String code) {
        return mapper.selectCount(new LambdaQueryWrapper<MeetingPO>().eq(MeetingPO::getCode, code)) > 0;
    }

    private Meeting toDomain(MeetingPO po) {
        Meeting m = new Meeting();
        m.setId(po.getId());
        m.setCode(po.getCode());
        m.setTitle(po.getTitle());
        m.setType(po.getType());
        m.setStatus(po.getStatus());
        m.setRoomId(po.getRoomId());
        m.setUseDate(po.getUseDate());
        m.setStartTime(po.getStartTime());
        m.setEndTime(po.getEndTime());
        m.setDeadline(po.getDeadline());
        m.setHost(po.getHost());
        m.setRecorder(po.getRecorder());
        m.setContent(po.getContent());
        m.setNoticeChannels(po.getNoticeChannels() == null ? List.of()
                : JsonUtils.parseArray(po.getNoticeChannels(), String.class));
        m.setRemindMinutes(po.getRemindMinutes());
        m.setSigninCode(po.getSigninCode());
        m.setArchivedAt(po.getArchivedAt());
        m.setTenantId(po.getTenantId());
        m.setDelFlag(po.getDelFlag());
        m.setCreateBy(po.getCreateBy());
        m.setCreateTime(po.getCreateTime());
        m.setUpdateBy(po.getUpdateBy());
        m.setUpdateTime(po.getUpdateTime());
        return m;
    }

    private MeetingPO toPO(Meeting m) {
        MeetingPO po = new MeetingPO();
        po.setId(m.getId());
        po.setCode(m.getCode());
        po.setTitle(m.getTitle());
        po.setType(m.getType());
        po.setStatus(m.getStatus());
        po.setRoomId(m.getRoomId());
        po.setUseDate(m.getUseDate());
        po.setStartTime(m.getStartTime());
        po.setEndTime(m.getEndTime());
        po.setDeadline(m.getDeadline());
        po.setHost(m.getHost());
        po.setRecorder(m.getRecorder());
        po.setContent(m.getContent());
        po.setNoticeChannels(JsonUtils.toJsonString(m.getNoticeChannels()));
        po.setRemindMinutes(m.getRemindMinutes());
        po.setSigninCode(m.getSigninCode());
        po.setArchivedAt(m.getArchivedAt());
        po.setTenantId(m.getTenantId());
        po.setDelFlag(m.getDelFlag() == null ? "0" : m.getDelFlag());
        po.setCreateBy(m.getCreateBy());
        po.setCreateTime(m.getCreateTime());
        po.setUpdateBy(m.getUpdateBy());
        po.setUpdateTime(m.getUpdateTime());
        return po;
    }
}
