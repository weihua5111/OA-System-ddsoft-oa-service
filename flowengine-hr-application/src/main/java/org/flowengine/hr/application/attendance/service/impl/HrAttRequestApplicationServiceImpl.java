package org.flowengine.hr.application.attendance.service.impl;

import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.json.utils.JsonUtils;
import org.flowengine.hr.application.attendance.cmd.HrAttRequestCmd;
import org.flowengine.hr.application.attendance.query.HrAttRequestQuery;
import org.flowengine.hr.application.attendance.service.HrAttRequestApplicationService;
import org.flowengine.hr.application.attendance.support.AttendanceRules;
import org.flowengine.hr.application.attendance.support.AttendanceRules.RequestDoc;
import org.flowengine.hr.application.core.support.HrAudit;
import org.flowengine.hr.application.core.support.HrPages;
import org.flowengine.hr.domain.attendance.entity.HrAttRequest;
import org.flowengine.hr.domain.attendance.entity.HrAttendanceGroup;
import org.flowengine.hr.domain.attendance.entity.HrLeaveType;
import org.flowengine.hr.domain.attendance.entity.HrSchedule;
import org.flowengine.hr.domain.attendance.entity.HrShift;
import org.flowengine.hr.domain.attendance.repository.HrAttRequestRepository;
import org.flowengine.hr.domain.attendance.repository.HrAttendanceGroupRepository;
import org.flowengine.hr.domain.attendance.repository.HrLeaveTypeRepository;
import org.flowengine.hr.domain.attendance.repository.HrScheduleRepository;
import org.flowengine.hr.domain.attendance.repository.HrShiftRepository;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.core.repository.HrEmployeeProjectionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * 考勤单据应用服务实现。
 * 20261117-chenweihua：create 走 AttendanceRules.requestModelError 模型校验（五类单据，
 * attendance-effects.ts L108-128 逐字口径）+ requestHours 计算落 hours（L91-106），状态置 draft；
 * submit/approve/effect 动作 T5 建。通用 update 仅 draft/rejected 可改（前端 request/use-request-drawer.ts
 * L29 editable 同口径——pending/approved/effected/cancelled 冻结防改坏已生效余额联动），
 * 不碰 userId/审批字段/overtimeRate（生效以 dayKind 实时推导，T5）；改时间/类型重校模型并重算 hours。
 * remove 同门仅 draft/rejected 可删（20261117-chenweihua R1，承接 T4 审查疑虑：防删已生效/审批中单据
 * 使余额联动流水失去单据锚点）。
 *
 * <p>store 查询的仓储等价（简报口径：shiftOfUser/balanceOf/employees 不移植，服务层等价查询）：
 * 员工存在性 → HrEmployeeProjectionRepository.selectEmployeeByUserId（sys_user 真源，不建第二份员工表）；
 * 班次解析 shiftOfUser（attendance-effects.ts L66-72）→ 排班行优先（selectByUserDate）→ 考勤组成员
 * （memberIds JSON 包含判定）→ 默认首班次（种子 shifts[0]=标准班；后端取最早创建行等价，见 resolveShift 注释）。
 * holidays 缺省空数组（演示态无法定节假日日历，effects L12 口径；后台日历接入预留）。
 */
@Service("hrAttRequestApplicationService")
@RequiredArgsConstructor
public class HrAttRequestApplicationServiceImpl implements HrAttRequestApplicationService {

    private final HrAttRequestRepository attRequestRepository;
    private final HrLeaveTypeRepository leaveTypeRepository;
    private final HrShiftRepository shiftRepository;
    private final HrScheduleRepository scheduleRepository;
    private final HrAttendanceGroupRepository attendanceGroupRepository;
    private final HrEmployeeProjectionRepository employeeProjectionRepository;

    private static final String FLAG_OFF = "0";
    private static final String DOC_DRAFT = "draft";
    private static final String DOC_REJECTED = "rejected";
    private static final String EMPTY_JSON_ARRAY = "[]";
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND = "考勤单据不存在或已删除";
    private static final DateTimeFormatter DATETIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    /** 20261117-chenweihua：五类单据白名单（与前端 attendance.ts HrAttRequestKind union 同口径） */
    private static final List<String> REQUEST_KINDS = List.of("leave", "businessTrip", "outing", "overtime", "punchFix");
    /** 需要班次解析的单据类型（加班按原始时长/补卡恒 0，不消费班次——requestHours 分支口径） */
    private static final List<String> SHIFT_KINDS = List.of("leave", "businessTrip", "outing");

    @Override
    public PageResult<HrAttRequest> page(int pageNum, int pageSize, HrAttRequestQuery query) {
        int num = HrPages.num(pageNum);
        int size = HrPages.size(pageSize);
        HrAttRequest condition = new HrAttRequest();
        if (query != null) {
            condition.setKind(query.getKind());
            condition.setUserId(query.getUserId());
            condition.setLeaveTypeId(query.getLeaveTypeId());
            condition.setApprovalStatus(query.getStatus());
        }
        return attRequestRepository.selectPage(num, size, condition);
    }

    @Override
    public HrAttRequest detail(Long id) {
        return requireExists(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(HrAttRequestCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("考勤单据信息不能为空");
        }
        if (StringUtils.isBlank(cmd.getKind())) {
            throw new ServiceException("请选择单据类型");
        }
        validateKind(cmd.getKind());
        if (cmd.getUserId() == null) {
            throw new ServiceException("请选择员工");
        }
        boolean employeeExists = employeeProjectionRepository.selectEmployeeByUserId(cmd.getUserId()) != null;
        HrLeaveType leaveType = cmd.getLeaveTypeId() == null ? null : leaveTypeRepository.selectById(cmd.getLeaveTypeId());
        HrShift shift = SHIFT_KINDS.contains(cmd.getKind())
                ? resolveShift(cmd.getUserId(), dateOf(cmd.getStartTime())) : null;
        String attachments = StringUtils.isBlank(cmd.getAttachments()) ? EMPTY_JSON_ARRAY : cmd.getAttachments();
        RequestDoc doc = new RequestDoc(cmd.getKind(), cmd.getStartTime(), cmd.getEndTime(),
                cmd.getReason(), hasAttachments(attachments));
        String error = AttendanceRules.requestModelError(doc, employeeExists, shift, leaveType, List.of());
        if (!error.isEmpty()) {
            throw new ServiceException(error);
        }
        double hours = AttendanceRules.requestHours(doc, shift, leaveType, List.of());
        LocalDateTime startTime = parseNormalized(doc.startTime());
        // 补卡单 start_time=end_time=补卡时刻（schema COMMENT 口径）
        LocalDateTime endTime = "punchFix".equals(cmd.getKind()) ? startTime : parseNormalized(doc.endTime());
        LocalDateTime now = LocalDateTime.now();
        String operator = HrAudit.userIdStr();
        HrAttRequest entity = new HrAttRequest();
        entity.setKind(cmd.getKind());
        entity.setUserId(cmd.getUserId());
        entity.setLeaveTypeId("leave".equals(cmd.getKind()) ? cmd.getLeaveTypeId() : null);
        entity.setStartTime(startTime);
        entity.setEndTime(endTime);
        entity.setHours(BigDecimal.valueOf(hours));
        entity.setReason(cmd.getReason());
        entity.setAgentId(cmd.getAgentId());
        // 加班倍率生效以 dayKind 实时推导为准（T5），创建态恒 0（schema DEFAULT 0）
        entity.setOvertimeRate(BigDecimal.ZERO);
        entity.setCompensatory(cmd.getCompensatory() != null && cmd.getCompensatory());
        entity.setAttachments(attachments);
        entity.setApprovalStatus(DOC_DRAFT);
        entity.setRemark(cmd.getRemark());
        entity.setDelFlag(FLAG_OFF);
        entity.setRevision(0);
        entity.setCreateBy(operator);
        entity.setCreateTime(now);
        entity.setUpdateBy(operator);
        entity.setUpdateTime(now);
        return attRequestRepository.insert(entity);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(HrAttRequestCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("考勤单据 id 不能为空");
        }
        HrAttRequest exist = requireExists(cmd.getId());
        if (cmd.getRevision() == null) {
            throw new ServiceException(CONFLICT_MSG);
        }
        // 状态门（前端 use-request-drawer.ts L29 editable 口径）：仅草稿/已驳回可改，
        // 防 pending/approved/effected 单据被通用 update 改坏时长与余额联动
        if (!DOC_DRAFT.equals(exist.getApprovalStatus()) && !DOC_REJECTED.equals(exist.getApprovalStatus())) {
            throw new ServiceException("仅草稿或已驳回的单据可修改");
        }
        // 先读后改：不碰 userId/审批字段/overtimeRate；合并入参与现值后重校模型重算 hours
        String kind = StringUtils.isNotBlank(cmd.getKind()) ? cmd.getKind() : exist.getKind();
        validateKind(kind);
        String startTime = cmd.getStartTime() != null ? cmd.getStartTime() : format(exist.getStartTime());
        String endTime = cmd.getEndTime() != null ? cmd.getEndTime() : format(exist.getEndTime());
        Long leaveTypeId = cmd.getLeaveTypeId() != null ? cmd.getLeaveTypeId() : exist.getLeaveTypeId();
        String reason = cmd.getReason() != null ? cmd.getReason() : exist.getReason();
        String attachments = cmd.getAttachments() != null
                ? (StringUtils.isBlank(cmd.getAttachments()) ? EMPTY_JSON_ARRAY : cmd.getAttachments())
                : exist.getAttachments();
        boolean employeeExists = employeeProjectionRepository.selectEmployeeByUserId(exist.getUserId()) != null;
        HrLeaveType leaveType = leaveTypeId == null ? null : leaveTypeRepository.selectById(leaveTypeId);
        HrShift shift = SHIFT_KINDS.contains(kind) ? resolveShift(exist.getUserId(), dateOf(startTime)) : null;
        RequestDoc doc = new RequestDoc(kind, startTime, endTime, reason, hasAttachments(attachments));
        String error = AttendanceRules.requestModelError(doc, employeeExists, shift, leaveType, List.of());
        if (!error.isEmpty()) {
            throw new ServiceException(error);
        }
        double hours = AttendanceRules.requestHours(doc, shift, leaveType, List.of());
        LocalDateTime start = parseNormalized(doc.startTime());
        exist.setKind(kind);
        exist.setLeaveTypeId("leave".equals(kind) ? leaveTypeId : null);
        exist.setStartTime(start);
        exist.setEndTime("punchFix".equals(kind) ? start : parseNormalized(doc.endTime()));
        exist.setHours(BigDecimal.valueOf(hours));
        exist.setReason(reason);
        if (cmd.getAgentId() != null) {
            exist.setAgentId(cmd.getAgentId());
        }
        if (cmd.getCompensatory() != null) {
            exist.setCompensatory(cmd.getCompensatory());
        }
        exist.setAttachments(attachments);
        if (cmd.getRemark() != null) {
            exist.setRemark(cmd.getRemark());
        }
        exist.setRevision(cmd.getRevision());
        exist.setUpdateBy(HrAudit.userIdStr());
        exist.setUpdateTime(LocalDateTime.now());
        if (attRequestRepository.updateById(exist) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void remove(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要删除的考勤单据");
        }
        // 状态门（20261117-chenweihua R1，照 update 既有门承接 T4 审查疑虑）：仅草稿/已驳回可删，
        // 审批中/已生效单据拒绝删除，防余额联动流水失去单据锚点；任一越权即整批拒绝（同一事务零写入）
        for (Long id : ids) {
            HrAttRequest exist = requireExists(id);
            if (!DOC_DRAFT.equals(exist.getApprovalStatus()) && !DOC_REJECTED.equals(exist.getApprovalStatus())) {
                throw new ServiceException("仅草稿或已驳回的单据可删除，审批中或已生效的单据禁止删除");
            }
        }
        attRequestRepository.deleteByIds(ids, HrAudit.userIdStr());
    }

    private HrAttRequest requireExists(Long id) {
        if (id == null) {
            throw new ServiceException("考勤单据 id 不能为空");
        }
        HrAttRequest exist = attRequestRepository.selectById(id);
        if (exist == null) {
            throw new ServiceException(NOT_FOUND);
        }
        return exist;
    }

    /** 20261117-chenweihua：照 B0 validateContractStatus 口径，非白名单值拒绝落库 */
    private void validateKind(String kind) {
        if (!REQUEST_KINDS.contains(kind)) {
            throw new ServiceException("单据类型非法，应为 leave/businessTrip/outing/overtime/punchFix");
        }
    }

    /**
     * 班次解析（attendance-effects.ts L66-72 shiftOfUser 仓储等价）：排班行优先 → 考勤组班次 → 默认首班次。
     * 默认班次：前端取 hdb.shifts[0]（种子插入序首个=标准班）；后端仓储分页按 create_time 倒序，
     * 取末行即最早创建行等价（班次量级远小于 500 上限；超上限时退化为页内最早，注释注明）。
     * 考勤组命中：前端取数组首个成员组；后端按 create_time 倒序遍历取首个命中组（多组成员归属歧义同前端存在，
     * 顺序口径差异已在交付报告注明）。组命中但班次已删 → 返回 null（前端 find undefined 同口径，不再落默认班次）。
     *
     * <p>退化行为补注（20261117-chenweihua R1 Minor-4，不改逻辑）：考勤组/班次双页扫描各只取首页
     * （create_time 倒序，上限 HrPages.MAX_PAGE_SIZE=500）——组成员超页时页外命中组漏判（退化落默认班次分支），
     * 班次超页时「末行=最早创建行」等价失效（退化为页内最早）。演示态量级远小于上限；后续下推方向：
     * 仓储专查替代全页扫描（按成员包含条件查组 / 按 create_time 升序 limit 1 取首班次），T5 或后续任务落地。
     */
    private HrShift resolveShift(Long userId, String date) {
        if (date != null) {
            try {
                HrSchedule sch = scheduleRepository.selectByUserDate(userId, LocalDate.parse(date));
                if (sch != null) {
                    return shiftRepository.selectById(sch.getShiftId());
                }
            } catch (java.time.format.DateTimeParseException e) {
                // 日期非法（历法不存在）：前端字符串比对无命中同口径，落考勤组/默认班次分支
            }
        }
        List<HrAttendanceGroup> groups = attendanceGroupRepository
                .selectPage(1, HrPages.MAX_PAGE_SIZE, null).getRows();
        for (HrAttendanceGroup group : groups) {
            if (memberContains(group.getMemberIds(), userId)) {
                return shiftRepository.selectById(group.getShiftId());
            }
        }
        List<HrShift> shifts = shiftRepository.selectPage(1, HrPages.MAX_PAGE_SIZE, null).getRows();
        return shifts.isEmpty() ? null : shifts.get(shifts.size() - 1);
    }

    /** memberIds JSON 数组成员判定（字符串/数字 id 兼容；解析失败视为非成员，不阻断单据校验） */
    private boolean memberContains(String memberIdsJson, Long userId) {
        if (StringUtils.isBlank(memberIdsJson)) {
            return false;
        }
        try {
            List<Object> members = JsonUtils.parseArray(memberIdsJson, Object.class);
            if (members == null) {
                return false;
            }
            String target = String.valueOf(userId);
            for (Object member : members) {
                if (target.equals(String.valueOf(member))) {
                    return true;
                }
            }
        } catch (Exception e) {
            return false;
        }
        return false;
    }

    /** 附件 JSON 数组非空判定（前端 doc.attachments.length 口径）；非数组文本拒绝落库防脏数据 */
    private boolean hasAttachments(String attachmentsJson) {
        if (StringUtils.isBlank(attachmentsJson) || EMPTY_JSON_ARRAY.equals(attachmentsJson.trim())) {
            return false;
        }
        if (!JsonUtils.isJsonArray(attachmentsJson)) {
            throw new ServiceException("附件须为 JSON 数组文本 [{name, url}]");
        }
        List<Object> items = JsonUtils.parseArray(attachmentsJson, Object.class);
        return items != null && !items.isEmpty();
    }

    /** 取 datetime 的日期段（前端 doc.startTime.slice(0, 10) 口径）；不足 10 字符返回 null */
    private String dateOf(String datetime) {
        return datetime != null && datetime.length() >= 10 ? datetime.substring(0, 10) : null;
    }

    /** 归一化后解析（requestModelError 已放行，此处必合法） */
    private LocalDateTime parseNormalized(String datetime) {
        return LocalDateTime.parse(AttendanceRules.normalizeDatetime(datetime), DATETIME);
    }

    private String format(LocalDateTime datetime) {
        return datetime == null ? null : datetime.format(DATETIME);
    }
}
