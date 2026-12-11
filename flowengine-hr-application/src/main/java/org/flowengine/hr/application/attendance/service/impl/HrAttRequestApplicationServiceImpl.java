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
import org.flowengine.hr.application.attendance.support.AttendanceShiftResolver;
import org.flowengine.hr.application.core.support.HrAudit;
import org.flowengine.hr.application.core.support.HrPages;
import org.flowengine.hr.domain.attendance.entity.HrAttRequest;
import org.flowengine.hr.domain.attendance.entity.HrLeaveType;
import org.flowengine.hr.domain.attendance.entity.HrShift;
import org.flowengine.hr.domain.attendance.repository.HrAttRequestRepository;
import org.flowengine.hr.domain.attendance.repository.HrLeaveTypeRepository;
import org.flowengine.domain.model.common.PageResult;
import org.flowengine.hr.domain.core.repository.HrEmployeeProjectionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * 考勤单据应用服务实现。
 * create 走 AttendanceRules.requestModelError 模型校验（五类单据，
 * attendance-effects.ts L108-128 逐字口径）+ requestHours 计算落 hours（L91-106），状态置 draft；
 * submit/approve/effect 动作 T5 建。通用 update 仅 draft/rejected 可改（前端 request/use-request-drawer.ts
 * L29 editable 同口径——pending/approved/effected/cancelled 冻结防改坏已生效余额联动），
 * 不碰 userId/审批字段/overtimeRate（生效以 dayKind 实时推导，T5）；改时间/类型重校模型并重算 hours。
 * remove 同门仅 draft/rejected 可删（ R1，承接 T4 审查疑虑：防删已生效/审批中单据
 * 使余额联动流水失去单据锚点）。
 *
 * <p>store 查询的仓储等价（需求说明口径：shiftOfUser/balanceOf/employees 不移植，服务层等价查询）：
 * 员工存在性 → HrEmployeeProjectionRepository.selectEmployeeByUserId（sys_user 真源，不建第二份员工表）；
 * 班次解析 shiftOfUser（attendance-effects.ts L66-72）→ AttendanceShiftResolver 共享组件
 * （ T5 抽出，逻辑原样：排班行优先 → 考勤组成员 → 默认首班次，与聚合服务共用防口径漂移）。
 * holidays 缺省空数组（演示态无法定节假日日历，effects L12 口径；后台日历接入预留）。
 * B4-T4：冻结 DTO 无 revision 字段，编辑 revision 回退先读值；乐观锁并发语义保留（WHERE revision，冲突仍抛）。
 *
 * <p>kind 白名单/状态门判定/附件归一/创建缺省/补丁语义收进 HrAttRequest 实体
 * （requireKind/normalizeAttachments/isEditable/initForCreate/applyUpdateFrom）；
 * 附件 JSON 数组非空判定（hasAttachments）依赖 JsonUtils（静态初始化需 Spring 容器），留在本服务；
 * requestModelError/requestHours 时长模型仍在 AttendanceRules 纯规则层（与聚合服务共用，不动）。
 */
@Service("hrAttRequestApplicationService")
@RequiredArgsConstructor
public class HrAttRequestApplicationServiceImpl implements HrAttRequestApplicationService {

    private final HrAttRequestRepository attRequestRepository;
    private final HrLeaveTypeRepository leaveTypeRepository;
    private final AttendanceShiftResolver shiftResolver;
    private final HrEmployeeProjectionRepository employeeProjectionRepository;

    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND = "考勤单据不存在或已删除";
    private static final DateTimeFormatter DATETIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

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
        HrAttRequest.requireKindSelected(cmd.getKind());
        HrAttRequest.requireKind(cmd.getKind());
        HrAttRequest.requireUser(cmd.getUserId());
        boolean employeeExists = employeeProjectionRepository.selectEmployeeByUserId(cmd.getUserId()) != null;
        HrLeaveType leaveType = cmd.getLeaveTypeId() == null ? null : leaveTypeRepository.selectById(cmd.getLeaveTypeId());
        HrShift shift = HrAttRequest.needsShift(cmd.getKind())
                ? shiftResolver.resolveShift(cmd.getUserId(), HrAttRequest.dateOf(cmd.getStartTime())) : null;
        String attachments = HrAttRequest.normalizeAttachments(cmd.getAttachments());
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
        entity.setLeaveTypeId(cmd.getLeaveTypeId());
        entity.setStartTime(startTime);
        entity.setEndTime(endTime);
        entity.setHours(BigDecimal.valueOf(hours));
        entity.setReason(cmd.getReason());
        entity.setAgentId(cmd.getAgentId());
        entity.setCompensatory(cmd.getCompensatory());
        entity.setAttachments(attachments);
        entity.setRemark(cmd.getRemark());
        entity.initForCreate(operator, now);
        return attRequestRepository.insert(entity);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(HrAttRequestCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("考勤单据 id 不能为空");
        }
        HrAttRequest exist = requireExists(cmd.getId());
        // 状态门（前端 use-request-drawer.ts L29 editable 口径）：仅草稿/已驳回可改，
        // 防 pending/approved/effected 单据被通用 update 改坏时长与余额联动
        if (!exist.isEditable()) {
            throw new ServiceException("仅草稿或已驳回的单据可修改");
        }
        // 先读后改：不碰 userId/审批字段/overtimeRate；合并入参与现值后重校模型重算 hours
        String kind = StringUtils.isNotBlank(cmd.getKind()) ? cmd.getKind() : exist.getKind();
        HrAttRequest.requireKind(kind);
        String startTime = cmd.getStartTime() != null ? cmd.getStartTime() : format(exist.getStartTime());
        String endTime = cmd.getEndTime() != null ? cmd.getEndTime() : format(exist.getEndTime());
        Long leaveTypeId = cmd.getLeaveTypeId() != null ? cmd.getLeaveTypeId() : exist.getLeaveTypeId();
        String reason = cmd.getReason() != null ? cmd.getReason() : exist.getReason();
        String attachments = cmd.getAttachments() != null
                ? HrAttRequest.normalizeAttachments(cmd.getAttachments())
                : exist.getAttachments();
        boolean employeeExists = employeeProjectionRepository.selectEmployeeByUserId(exist.getUserId()) != null;
        HrLeaveType leaveType = leaveTypeId == null ? null : leaveTypeRepository.selectById(leaveTypeId);
        HrShift shift = HrAttRequest.needsShift(kind) ? shiftResolver.resolveShift(exist.getUserId(), HrAttRequest.dateOf(startTime)) : null;
        RequestDoc doc = new RequestDoc(kind, startTime, endTime, reason, hasAttachments(attachments));
        String error = AttendanceRules.requestModelError(doc, employeeExists, shift, leaveType, List.of());
        if (!error.isEmpty()) {
            throw new ServiceException(error);
        }
        double hours = AttendanceRules.requestHours(doc, shift, leaveType, List.of());
        LocalDateTime start = parseNormalized(doc.startTime());
        HrAttRequest patch = new HrAttRequest();
        patch.setKind(kind);
        patch.setLeaveTypeId(leaveTypeId);
        patch.setStartTime(start);
        patch.setEndTime("punchFix".equals(kind) ? start : parseNormalized(doc.endTime()));
        patch.setHours(BigDecimal.valueOf(hours));
        patch.setReason(reason);
        patch.setAttachments(attachments);
        patch.setAgentId(cmd.getAgentId());
        patch.setCompensatory(cmd.getCompensatory());
        patch.setRemark(cmd.getRemark());
        patch.setRevision(cmd.getRevision());
        exist.applyUpdateFrom(patch);
        exist.markUpdated(HrAudit.userIdStr(), LocalDateTime.now());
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
        // 状态门（ R1，照 update 既有门承接 T4 审查疑虑）：仅草稿/已驳回可删，
        // 审批中/已生效单据拒绝删除，防余额联动流水失去单据锚点；任一越权即整批拒绝（同一事务零写入）。
        // B1-T6 Nit-C 备案：先检后删存在「检后他事务把单据推进 pending/approved」
        // 的并发窗口——与通用 update 门同构接受（仓储 deleteByIds 是通用逻辑删端口不动，不加专用条件删）；
        // 窗口内被推进的单据极小概率被删，演示态量级可接受，根治方向是条件删 WHERE approval_status IN(...)
        // 下推仓储专用端口（留后续任务，与 daily 唯一索引根治不同——删除无唯一性不变量可兜底）。
        for (Long id : ids) {
            HrAttRequest exist = requireExists(id);
            if (!exist.isEditable()) {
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

    /** 附件 JSON 数组非空判定（前端 doc.attachments.length 口径）；非数组文本拒绝落库防脏数据。
     * JsonUtils 静态初始化需 Spring 容器（框架依赖），按协议留在应用层，不进实体。 */
    private boolean hasAttachments(String attachmentsJson) {
        if (StringUtils.isBlank(attachmentsJson) || "[]".equals(attachmentsJson.trim())) {
            return false;
        }
        if (!JsonUtils.isJsonArray(attachmentsJson)) {
            throw new ServiceException("附件须为 JSON 数组文本 [{name, url}]");
        }
        List<Object> items = JsonUtils.parseArray(attachmentsJson, Object.class);
        return items != null && !items.isEmpty();
    }

    /** 归一化后解析（requestModelError 已放行，此处必合法） */
    private LocalDateTime parseNormalized(String datetime) {
        return LocalDateTime.parse(AttendanceRules.normalizeDatetime(datetime), DATETIME);
    }

    private String format(LocalDateTime datetime) {
        return datetime == null ? null : datetime.format(DATETIME);
    }
}