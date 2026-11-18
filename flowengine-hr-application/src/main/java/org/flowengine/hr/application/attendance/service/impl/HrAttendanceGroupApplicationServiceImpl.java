package org.flowengine.hr.application.attendance.service.impl;

import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.hr.application.attendance.cmd.HrAttendanceGroupCmd;
import org.flowengine.hr.application.attendance.query.HrAttendanceGroupQuery;
import org.flowengine.hr.application.attendance.service.HrAttendanceGroupApplicationService;
import org.flowengine.hr.application.core.support.HrAudit;
import org.flowengine.hr.application.core.support.HrPages;
import org.flowengine.hr.domain.attendance.entity.HrAttendanceGroup;
import org.flowengine.hr.domain.attendance.repository.HrAttendanceGroupRepository;
import org.flowengine.hr.domain.common.PageResult;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 考勤组应用服务实现。
 * 20261117-chenweihua：kind 白名单 fixed/scheduled/free（前端 HrAttendanceGroup.kind union 同口径）；
 * memberIds/deptIds JSON 整块 String 透传（照 B0 attachments 口径，缺省 []）；
 * 先读后改/审计/乐观锁照 B0。
 * 20261117-chenweihua B4-T4：冻结 DTO 无 revision 字段，编辑 revision 回退先读值；乐观锁并发语义保留（WHERE revision，冲突仍抛）。
 */
@Service("hrAttendanceGroupApplicationService")
@RequiredArgsConstructor
public class HrAttendanceGroupApplicationServiceImpl implements HrAttendanceGroupApplicationService {

    private final HrAttendanceGroupRepository attendanceGroupRepository;

    private static final String FLAG_OFF = "0";
    private static final String EMPTY_JSON_ARRAY = "[]";
    private static final String KIND_FIXED = "fixed";
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND = "考勤组不存在或已删除";
    /** 20261117-chenweihua：考勤制度三值白名单（与前端 attendance.ts kind union 同口径） */
    private static final List<String> GROUP_KINDS = List.of("fixed", "scheduled", "free");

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
        if (StringUtils.isBlank(cmd.getName())) {
            throw new ServiceException("请填写考勤组名称");
        }
        String kind = StringUtils.isBlank(cmd.getKind()) ? KIND_FIXED : cmd.getKind();
        validateKind(kind);
        LocalDateTime now = LocalDateTime.now();
        String operator = HrAudit.userIdStr();
        HrAttendanceGroup entity = new HrAttendanceGroup();
        entity.setName(cmd.getName().trim());
        entity.setKind(kind);
        entity.setMemberIds(StringUtils.isBlank(cmd.getMemberIds()) ? EMPTY_JSON_ARRAY : cmd.getMemberIds());
        entity.setDeptIds(StringUtils.isBlank(cmd.getDeptIds()) ? EMPTY_JSON_ARRAY : cmd.getDeptIds());
        entity.setShiftId(cmd.getShiftId());
        entity.setOvertimeEnabled(cmd.getOvertimeEnabled() != null && cmd.getOvertimeEnabled());
        entity.setRemark(cmd.getRemark());
        entity.setDelFlag(FLAG_OFF);
        entity.setRevision(0);
        entity.setCreateBy(operator);
        entity.setCreateTime(now);
        entity.setUpdateBy(operator);
        entity.setUpdateTime(now);
        return attendanceGroupRepository.insert(entity);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(HrAttendanceGroupCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("考勤组 id 不能为空");
        }
        HrAttendanceGroup exist = requireExists(cmd.getId());
        // 先读后改：JSON 整块字段 null 不动、非 null 覆盖（空串归一 []）
        if (StringUtils.isNotBlank(cmd.getName())) {
            exist.setName(cmd.getName().trim());
        }
        if (StringUtils.isNotBlank(cmd.getKind())) {
            validateKind(cmd.getKind());
            exist.setKind(cmd.getKind());
        }
        if (cmd.getMemberIds() != null) {
            exist.setMemberIds(StringUtils.isBlank(cmd.getMemberIds()) ? EMPTY_JSON_ARRAY : cmd.getMemberIds());
        }
        if (cmd.getDeptIds() != null) {
            exist.setDeptIds(StringUtils.isBlank(cmd.getDeptIds()) ? EMPTY_JSON_ARRAY : cmd.getDeptIds());
        }
        if (cmd.getShiftId() != null) {
            exist.setShiftId(cmd.getShiftId());
        }
        if (cmd.getOvertimeEnabled() != null) {
            exist.setOvertimeEnabled(cmd.getOvertimeEnabled());
        }
        if (cmd.getRemark() != null) {
            exist.setRemark(cmd.getRemark());
        }
        // 20261117-chenweihua B4-T4：冻结 DTO 无 revision 字段，null 回退先读值；WHERE revision 乐观锁并发语义保留（冲突仍抛）
        exist.setRevision(cmd.getRevision() != null ? cmd.getRevision() : exist.getRevision());
        exist.setUpdateBy(HrAudit.userIdStr());
        exist.setUpdateTime(LocalDateTime.now());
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

    /** 20261117-chenweihua：照 B0 validateContractStatus 口径，非白名单值拒绝落库 */
    private void validateKind(String kind) {
        if (!GROUP_KINDS.contains(kind)) {
            throw new ServiceException("考勤制度非法，应为 fixed/scheduled/free");
        }
    }
}
