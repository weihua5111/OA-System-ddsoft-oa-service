package org.flowengine.pm.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.domain.model.common.PageResult;
import org.flowengine.infrastructure.pm.mapper.PmWorklogMapper;
import org.flowengine.infrastructure.pm.persistence.PmWorklogPO;
import org.flowengine.infrastructure.pm.persistence.converter.PmWorklogConverter;
import org.flowengine.pm.domain.model.entity.PmWorklog;
import org.flowengine.pm.domain.repository.PmWorklogRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.Collections;
import java.util.List;

/** pm_worklog 仓储实现（：照 avue 模板，del_flag 显式过滤、乐观锁显式 WHERE；M4 pm P3：查询拼装自应用层逐字下沉） */
@Slf4j
@RequiredArgsConstructor
@Repository
public class PmWorklogRepositoryImpl implements PmWorklogRepository {

    private final PmWorklogMapper mapper;
    private static final String DELETED = "1";
    private static final String NOT_DELETED = "0";

    @Override
    public PmWorklog selectById(Long id) {
        LambdaQueryWrapper<PmWorklogPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmWorklogPO::getId, id);
        wrapper.eq(PmWorklogPO::getDelFlag, NOT_DELETED);
        return PmWorklogConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public List<PmWorklog> selectByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Collections.emptyList();
        }
        LambdaQueryWrapper<PmWorklogPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(PmWorklogPO::getId, ids);
        wrapper.eq(PmWorklogPO::getDelFlag, NOT_DELETED);
        return PmWorklogConverter.toDomainList(mapper.selectList(wrapper));
    }

    @Override
    public PageResult<PmWorklog> selectPageByFilter(int pageNum, int pageSize, Long projectId, Long taskId, Long userId,
                                                    String status, LocalDate dateFrom, LocalDate dateTo) {
        LambdaQueryWrapper<PmWorklogPO> wrapper = buildFilter(projectId, taskId, userId, status, dateFrom, dateTo);
        wrapper.orderByDesc(PmWorklogPO::getWorkDate).orderByDesc(PmWorklogPO::getCreateTime);
        wrapper.eq(PmWorklogPO::getDelFlag, NOT_DELETED);
        Page<PmWorklogPO> page = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(PmWorklogConverter.toDomainList(page.getRecords()), page.getTotal(), pageNum, pageSize);
    }

    @Override
    public List<PmWorklog> selectListByFilter(Long projectId, Long taskId, Long userId,
                                              String status, LocalDate dateFrom, LocalDate dateTo) {
        LambdaQueryWrapper<PmWorklogPO> wrapper = buildFilter(projectId, taskId, userId, status, dateFrom, dateTo);
        wrapper.orderByDesc(PmWorklogPO::getWorkDate).orderByDesc(PmWorklogPO::getCreateTime);
        wrapper.eq(PmWorklogPO::getDelFlag, NOT_DELETED);
        return PmWorklogConverter.toDomainList(mapper.selectList(wrapper));
    }

    private LambdaQueryWrapper<PmWorklogPO> buildFilter(Long projectId, Long taskId, Long userId,
                                                        String status, LocalDate dateFrom, LocalDate dateTo) {
        LambdaQueryWrapper<PmWorklogPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(projectId != null, PmWorklogPO::getProjectId, projectId);
        wrapper.eq(taskId != null, PmWorklogPO::getTaskId, taskId);
        wrapper.eq(userId != null, PmWorklogPO::getUserId, userId);
        wrapper.eq(StringUtils.isNotBlank(status), PmWorklogPO::getStatus, status);
        wrapper.ge(dateFrom != null, PmWorklogPO::getWorkDate, dateFrom);
        wrapper.le(dateTo != null, PmWorklogPO::getWorkDate, dateTo);
        return wrapper;
    }

    @Override
    public List<PmWorklog> selectSubmittedTop(int limit, Collection<Long> projectIds) {
        if (projectIds != null && projectIds.isEmpty()) {
            return Collections.emptyList();
        }
        LambdaQueryWrapper<PmWorklogPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmWorklogPO::getStatus, "submitted").orderByDesc(PmWorklogPO::getCreateTime)
               .last("LIMIT " + limit);
        if (projectIds != null) {
            wrapper.in(PmWorklogPO::getProjectId, projectIds);
        }
        wrapper.eq(PmWorklogPO::getDelFlag, NOT_DELETED);
        return PmWorklogConverter.toDomainList(mapper.selectList(wrapper));
    }

    @Override
    public List<PmWorklog> selectDayCountHours(Long userId, LocalDate workDate, Collection<String> dayCountStatuses,
                                               Long excludeId) {
        LambdaQueryWrapper<PmWorklogPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.select(PmWorklogPO::getHours);
        wrapper.eq(PmWorklogPO::getUserId, userId).eq(PmWorklogPO::getWorkDate, workDate);
        wrapper.in(PmWorklogPO::getStatus, dayCountStatuses);
        wrapper.ne(excludeId != null, PmWorklogPO::getId, excludeId);
        wrapper.eq(PmWorklogPO::getDelFlag, NOT_DELETED);
        return PmWorklogConverter.toDomainList(mapper.selectList(wrapper));
    }

    @Override
    public List<PmWorklog> selectApprovedHours(Long projectId, LocalDate from, LocalDate to) {
        LambdaQueryWrapper<PmWorklogPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.select(PmWorklogPO::getHours);
        wrapper.eq(PmWorklogPO::getProjectId, projectId).eq(PmWorklogPO::getStatus, "approved");
        wrapper.ge(PmWorklogPO::getWorkDate, from).le(PmWorklogPO::getWorkDate, to);
        wrapper.eq(PmWorklogPO::getDelFlag, NOT_DELETED);
        return PmWorklogConverter.toDomainList(mapper.selectList(wrapper));
    }

    @Override
    public List<PmWorklog> selectStatsRows(Long projectId, LocalDate dateFrom, LocalDate dateTo) {
        LambdaQueryWrapper<PmWorklogPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.select(PmWorklogPO::getUserId, PmWorklogPO::getUserName, PmWorklogPO::getWorkType, PmWorklogPO::getHours);
        wrapper.eq(PmWorklogPO::getProjectId, projectId).eq(PmWorklogPO::getStatus, "approved");
        wrapper.ge(dateFrom != null, PmWorklogPO::getWorkDate, dateFrom);
        wrapper.le(dateTo != null, PmWorklogPO::getWorkDate, dateTo);
        wrapper.eq(PmWorklogPO::getDelFlag, NOT_DELETED);
        return PmWorklogConverter.toDomainList(mapper.selectList(wrapper));
    }

    @Override
    public List<PmWorklog> selectByTaskIds(Collection<Long> taskIds) {
        if (taskIds == null || taskIds.isEmpty()) {
            return Collections.emptyList();
        }
        LambdaQueryWrapper<PmWorklogPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(PmWorklogPO::getTaskId, taskIds);
        wrapper.eq(PmWorklogPO::getDelFlag, NOT_DELETED);
        return PmWorklogConverter.toDomainList(mapper.selectList(wrapper));
    }

    @Override
    public long countRedFlushOf(Long worklogId, String rejectedStatus) {
        LambdaQueryWrapper<PmWorklogPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmWorklogPO::getRedFlushOf, worklogId).ne(PmWorklogPO::getStatus, rejectedStatus);
        wrapper.eq(PmWorklogPO::getDelFlag, NOT_DELETED);
        return mapper.selectCount(wrapper);
    }

    @Override
    public int insert(PmWorklog entity) {
        PmWorklogPO po = PmWorklogConverter.toPO(entity);
        int rows = mapper.insert(po);
        // 雪花 ID 由 MP 在 PO 侧生成，必须回写域实体（调用方 insert 后即读 entity.getId()）
        entity.setId(po.getId());
        return rows;
    }

    @Override
    public int updateWithVersion(PmWorklog patch, Integer expectedVersion) {
        LambdaUpdateWrapper<PmWorklogPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(PmWorklogPO::getId, patch.getId());
        wrapper.eq(PmWorklogPO::getDelFlag, NOT_DELETED);
        if (expectedVersion != null) {
            wrapper.eq(PmWorklogPO::getVersion, expectedVersion);
        }
        wrapper
               .set(patch.getProjectId() != null, PmWorklogPO::getProjectId, patch.getProjectId())
               .set(patch.getTaskId() != null, PmWorklogPO::getTaskId, patch.getTaskId())
               .set(patch.getUserId() != null, PmWorklogPO::getUserId, patch.getUserId())
               .set(patch.getUserName() != null, PmWorklogPO::getUserName, patch.getUserName())
               .set(patch.getWorkDate() != null, PmWorklogPO::getWorkDate, patch.getWorkDate())
               .set(patch.getHours() != null, PmWorklogPO::getHours, patch.getHours())
               .set(patch.getWorkType() != null, PmWorklogPO::getWorkType, patch.getWorkType())
               .set(patch.getRemark() != null, PmWorklogPO::getRemark, patch.getRemark())
               .set(patch.getStatus() != null, PmWorklogPO::getStatus, patch.getStatus())
               .set(patch.getApproverId() != null, PmWorklogPO::getApproverId, patch.getApproverId())
               .set(patch.getApproverName() != null, PmWorklogPO::getApproverName, patch.getApproverName())
               .set(patch.getApprovedAt() != null, PmWorklogPO::getApprovedAt, patch.getApprovedAt())
               .set(patch.getRejectReason() != null, PmWorklogPO::getRejectReason, patch.getRejectReason())
               .set(patch.getRedFlushOf() != null, PmWorklogPO::getRedFlushOf, patch.getRedFlushOf())
               .set(PmWorklogPO::getUpdateBy, patch.getUpdateBy())
               .set(PmWorklogPO::getUpdateTime, patch.getUpdateTime())
               .setSql("version = version + 1");
        return mapper.update(null, wrapper);
    }

    @Override
    public int deleteByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<PmWorklogPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(PmWorklogPO::getId, ids)
               .eq(PmWorklogPO::getDelFlag, NOT_DELETED)
               .set(PmWorklogPO::getDelFlag, DELETED)
               .set(PmWorklogPO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public List<PmWorklog> selectByProjectId(Long projectId) {
        LambdaQueryWrapper<PmWorklogPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(PmWorklogPO::getProjectId, projectId);
        wrapper.eq(PmWorklogPO::getDelFlag, NOT_DELETED);
        return PmWorklogConverter.toDomainList(mapper.selectList(wrapper));
    }
}
