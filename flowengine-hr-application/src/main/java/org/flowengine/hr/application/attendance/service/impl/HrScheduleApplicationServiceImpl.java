package org.flowengine.hr.application.attendance.service.impl;

import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.hr.application.attendance.cmd.HrScheduleCmd;
import org.flowengine.hr.application.attendance.query.HrScheduleQuery;
import org.flowengine.hr.application.attendance.service.HrScheduleApplicationService;
import org.flowengine.hr.application.core.support.HrAudit;
import org.flowengine.hr.application.core.support.HrDates;
import org.flowengine.hr.application.core.support.HrPages;
import org.flowengine.hr.domain.attendance.entity.HrSchedule;
import org.flowengine.hr.domain.attendance.repository.HrScheduleRepository;
import org.flowengine.hr.domain.attendance.repository.HrShiftRepository;
import org.flowengine.hr.domain.common.PageResult;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 排班应用服务实现。
 * 20261117-chenweihua：同 (userId,workDate) 唯一性服务层收敛（审查 Issue5 承接——DB 仅普通索引
 * idx_hr_schedule_user_date 无唯一约束，create/update 前置查重抛业务异常）。
 * 并发窗口残留风险：查重与插入非原子，两并发请求可能同时通过查重各插一行（DB 无唯一约束兜底）；
 * 彻底收口需部分唯一索引（照 hr_leave_balance 先例）或串行化锁，留后续迁移裁决，此处注释注明。
 * userId 归属不可迁移（照 B0）；契约 date 映射 workDate 列；班次必须存在（防悬空引用致时长计算落空）。
 * 20261117-chenweihua B4-T4：冻结 DTO 无 revision 字段，编辑 revision 回退先读值；乐观锁并发语义保留（WHERE revision，冲突仍抛）。
 */
@Service("hrScheduleApplicationService")
@RequiredArgsConstructor
public class HrScheduleApplicationServiceImpl implements HrScheduleApplicationService {

    private final HrScheduleRepository scheduleRepository;
    private final HrShiftRepository shiftRepository;

    private static final String FLAG_OFF = "0";
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND = "排班不存在或已删除";
    private static final String DUPLICATE_MSG = "该员工当日已有排班，请勿重复排班";

    @Override
    public PageResult<HrSchedule> page(int pageNum, int pageSize, HrScheduleQuery query) {
        int num = HrPages.num(pageNum);
        int size = HrPages.size(pageSize);
        HrSchedule condition = new HrSchedule();
        if (query != null) {
            condition.setUserId(query.getUserId());
            condition.setWorkDate(HrDates.parse(query.getDate(), "排班"));
            condition.setShiftId(query.getShiftId());
        }
        return scheduleRepository.selectPage(num, size, condition);
    }

    @Override
    public HrSchedule detail(Long id) {
        return requireExists(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(HrScheduleCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("排班信息不能为空");
        }
        if (cmd.getUserId() == null) {
            throw new ServiceException("请选择员工");
        }
        LocalDate workDate = HrDates.parse(cmd.getDate(), "排班");
        if (workDate == null) {
            throw new ServiceException("请选择排班日期");
        }
        if (cmd.getShiftId() == null) {
            throw new ServiceException("请选择班次");
        }
        requireShiftExists(cmd.getShiftId());
        requireUnique(cmd.getUserId(), workDate, null);
        LocalDateTime now = LocalDateTime.now();
        String operator = HrAudit.userIdStr();
        HrSchedule entity = new HrSchedule();
        entity.setUserId(cmd.getUserId());
        entity.setWorkDate(workDate);
        entity.setShiftId(cmd.getShiftId());
        entity.setRemark(cmd.getRemark());
        entity.setDelFlag(FLAG_OFF);
        entity.setRevision(0);
        entity.setCreateBy(operator);
        entity.setCreateTime(now);
        entity.setUpdateBy(operator);
        entity.setUpdateTime(now);
        return scheduleRepository.insert(entity);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(HrScheduleCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("排班 id 不能为空");
        }
        HrSchedule exist = requireExists(cmd.getId());
        // 先读后改：不碰 userId（归属不可迁移）；改期/改班次重校唯一性与班次存在性
        if (cmd.getDate() != null) {
            LocalDate workDate = HrDates.parse(cmd.getDate(), "排班");
            if (workDate == null) {
                throw new ServiceException("请选择排班日期");
            }
            exist.setWorkDate(workDate);
        }
        if (cmd.getShiftId() != null) {
            requireShiftExists(cmd.getShiftId());
            exist.setShiftId(cmd.getShiftId());
        }
        requireUnique(exist.getUserId(), exist.getWorkDate(), exist.getId());
        if (cmd.getRemark() != null) {
            exist.setRemark(cmd.getRemark());
        }
        // 20261117-chenweihua B4-T4：冻结 DTO 无 revision 字段，null 回退先读值；WHERE revision 乐观锁并发语义保留（冲突仍抛）
        exist.setRevision(cmd.getRevision() != null ? cmd.getRevision() : exist.getRevision());
        exist.setUpdateBy(HrAudit.userIdStr());
        exist.setUpdateTime(LocalDateTime.now());
        if (scheduleRepository.updateById(exist) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void remove(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要删除的排班");
        }
        scheduleRepository.deleteByIds(ids, HrAudit.userIdStr());
    }

    private HrSchedule requireExists(Long id) {
        if (id == null) {
            throw new ServiceException("排班 id 不能为空");
        }
        HrSchedule exist = scheduleRepository.selectById(id);
        if (exist == null) {
            throw new ServiceException(NOT_FOUND);
        }
        return exist;
    }

    private void requireShiftExists(Long shiftId) {
        if (shiftRepository.selectById(shiftId) == null) {
            throw new ServiceException("班次不存在或已删除");
        }
    }

    /** 同人同日唯一（排除自身 id）：仓储 selectByUserDate 只查未删除，逻辑删后可复排 */
    private void requireUnique(Long userId, LocalDate workDate, Long selfId) {
        HrSchedule exist = scheduleRepository.selectByUserDate(userId, workDate);
        if (exist != null && !exist.getId().equals(selfId)) {
            throw new ServiceException(DUPLICATE_MSG);
        }
    }
}
