package org.flowengine.hr.application.attendance.service.impl;

import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.hr.application.attendance.cmd.HrAttendanceGroupCmd;
import org.flowengine.hr.application.attendance.query.HrAttendanceGroupQuery;
import org.flowengine.hr.application.attendance.service.HrAttendanceGroupApplicationService;
import org.flowengine.hr.application.core.support.HrAudit;
import org.flowengine.hr.application.core.support.HrPages;
import org.flowengine.hr.domain.attendance.entity.HrAttendanceGroup;
import org.flowengine.hr.domain.attendance.repository.HrAttendanceGroupRepository;
import org.flowengine.domain.model.common.PageResult;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 考勤组应用服务实现。
 * kind 白名单 fixed/scheduled/free（前端 HrAttendanceGroup.kind union 同口径）；
 * memberIds/deptIds JSON 整块 String 透传（照 B0 attachments 口径，缺省 []）；
 * 先读后改/审计/乐观锁照 B0。
 * B4-T4：冻结 DTO 无 revision 字段，编辑 revision 回退先读值；乐观锁并发语义保留（WHERE revision，冲突仍抛）。
 * 白名单/缺省/JSON 归一/补丁语义收进 HrAttendanceGroup 实体（requireName/defaultKind/requireKind/
 * normalizeJsonArray/initForCreate/applyUpdateFrom），本服务只留仓储编排与登录态审计取值。
 */
@Service("hrAttendanceGroupApplicationService")
@RequiredArgsConstructor
public class HrAttendanceGroupApplicationServiceImpl implements HrAttendanceGroupApplicationService {

    private final HrAttendanceGroupRepository attendanceGroupRepository;

    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND = "考勤组不存在或已删除";

    @Override
    public PageResult<HrAttendanceGroup> page(int pageNum, int pageSize, HrAttendanceGroupQuery query) {
        int num = HrPages.num(pageNum);
        int size = HrPages.size(pageSize);
        HrAttendanceGroup condition = new HrAttendanceGroup();
        if (query != null) {
            condition.setName(query.getName());
            condition.setKind(query.getKind());
            condition.setShiftId(query.getShiftId());
            condition.setOvertimeEnabled(query.getOvertimeEnabled());
        }
        return attendanceGroupRepository.selectPage(num, size, condition);
    }

    @Override
    public HrAttendanceGroup detail(Long id) {
        return requireExists(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(HrAttendanceGroupCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("考勤组信息不能为空");
        }
        LocalDateTime now = LocalDateTime.now();
        String operator = HrAudit.userIdStr();
        HrAttendanceGroup entity = new HrAttendanceGroup();
        entity.setName(HrAttendanceGroup.requireName(cmd.getName()));
        String kind = HrAttendanceGroup.defaultKind(cmd.getKind());
        HrAttendanceGroup.requireKind(kind);
        entity.setKind(kind);
        entity.setMemberIds(cmd.getMemberIds());
        entity.setDeptIds(cmd.getDeptIds());
        entity.setShiftId(cmd.getShiftId());
        entity.setOvertimeEnabled(cmd.getOvertimeEnabled());
        entity.setRemark(cmd.getRemark());
        entity.initForCreate(operator, now);
        return attendanceGroupRepository.insert(entity);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(HrAttendanceGroupCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("考勤组 id 不能为空");
        }
        HrAttendanceGroup exist = requireExists(cmd.getId());
        // 先读后改：JSON 整块字段 null 不动、非 null 覆盖（空串归一 []）；补丁语义与 revision 回退见实体 applyUpdateFrom
        HrAttendanceGroup patch = new HrAttendanceGroup();
        patch.setName(cmd.getName());
        patch.setKind(cmd.getKind());
        patch.setMemberIds(cmd.getMemberIds());
        patch.setDeptIds(cmd.getDeptIds());
        patch.setShiftId(cmd.getShiftId());
        patch.setOvertimeEnabled(cmd.getOvertimeEnabled());
        patch.setRemark(cmd.getRemark());
        patch.setRevision(cmd.getRevision());
        exist.applyUpdateFrom(patch);
        exist.markUpdated(HrAudit.userIdStr(), LocalDateTime.now());
        if (attendanceGroupRepository.updateById(exist) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void remove(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要删除的考勤组");
        }
        attendanceGroupRepository.deleteByIds(ids, HrAudit.userIdStr());
    }

    private HrAttendanceGroup requireExists(Long id) {
        if (id == null) {
            throw new ServiceException("考勤组 id 不能为空");
        }
        HrAttendanceGroup exist = attendanceGroupRepository.selectById(id);
        if (exist == null) {
            throw new ServiceException(NOT_FOUND);
        }
        return exist;
    }
}
