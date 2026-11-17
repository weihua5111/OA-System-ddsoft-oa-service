package org.flowengine.partner.application.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.SnowflakeIdUtils;
import org.flowengine.partner.application.cmd.PartnerAlertResolveCmd;
import org.flowengine.partner.application.cmd.PartnerAuditCompleteCmd;
import org.flowengine.partner.application.cmd.PartnerAuditFindingCmd;
import org.flowengine.partner.application.cmd.PartnerAuditPlanCmd;
import org.flowengine.partner.application.cmd.PartnerAuditVerifyCmd;
import org.flowengine.partner.application.service.FePartnerAuditService;
import org.flowengine.partner.application.support.PartnerAudit;
import org.flowengine.partner.application.support.PortalTradeCalc;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerAuditFinding;
import org.flowengine.partner.domain.entity.FePartnerAuditPlan;
import org.flowengine.partner.domain.entity.FePartnerMonitorAlert;
import org.flowengine.partner.domain.enums.PartnerAlertStatusEnum;
import org.flowengine.partner.domain.enums.PartnerAuditStatusEnum;
import org.flowengine.partner.domain.enums.PartnerAuditTypeEnum;
import org.flowengine.partner.domain.enums.PartnerFindingCategoryEnum;
import org.flowengine.partner.domain.enums.PartnerFindingSeverityEnum;
import org.flowengine.partner.domain.enums.PartnerFindingStatusEnum;
import org.flowengine.partner.domain.query.FePartnerAuditFindingQuery;
import org.flowengine.partner.domain.query.FePartnerAuditPlanQuery;
import org.flowengine.partner.domain.query.FePartnerMonitorAlertQuery;
import org.flowengine.partner.domain.repository.FePartnerAuditFindingRepository;
import org.flowengine.partner.domain.repository.FePartnerAuditPlanRepository;
import org.flowengine.partner.domain.repository.FePartnerMonitorAlertRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 专项合规审计族应用服务实现（契约 05 卷 §5.7 / 附录 A.100.16，真源 demo/audit.ts）。
 *
 * <p>20261116-chenweihua：只注入 Repository 端口（00 卷分层铁律）。三资源一个族服务（商机族先例）。
 * 业务规则逐条复刻 demo：计划状态机（planned→in_progress→completed，planned/in_progress 可 cancelled）、
 * 发现项四态闭环（open→rectifying→verified→closed，验证未通过退回 open 清空 rectifyNote）、
 * 整改期限按严重度（RECTIFY_DAYS major30/minor60/observation90）、验证人≠整改责任人（不相容职务分离）、
 * 告警 open→acknowledged→resolved（已解除不可重复处理）。</p>
 *
 * <p>与 demo 的后端口径差异（均记录 §5.13）：编号前缀+年份+完整雪花（demo 年份序号尾 4 位仅演示态会碰撞）；
 * 发现项 partnerId 借父审核派生且校验所属审核存在；严重度/分类/类型按附录必填枚举校验；
 * 读面补充三 list（audit 无 owner 列不做三档收敛）；monitorAlert 契约无 create 端点。</p>
 */
@Slf4j
@Service("partnerAuditService")
@RequiredArgsConstructor
public class FePartnerAuditServiceImpl implements FePartnerAuditService {

    private final FePartnerAuditPlanRepository planRepository;
    private final FePartnerAuditFindingRepository findingRepository;
    private final FePartnerMonitorAlertRepository alertRepository;

    private static final int MAX_PAGE_SIZE = 500;
    private static final int DEFAULT_PAGE_SIZE = 10;
    private static final String FLAG_OFF = "0";
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final BigDecimal SCORE_MAX = new BigDecimal("100");

    // ==================== 列表（读面补充） ====================

    @Override
    public PageResult<FePartnerAuditPlan> pagePlan(int pageNum, int pageSize, FePartnerAuditPlanQuery query) {
        int pn = normalizePageNum(pageNum);
        int ps = normalizePageSize(pageSize);
        FePartnerAuditPlanQuery q = query == null ? new FePartnerAuditPlanQuery() : query;
        return planRepository.selectPage(pn, ps, q);
    }

    @Override
    public PageResult<FePartnerAuditFinding> pageFinding(int pageNum, int pageSize, FePartnerAuditFindingQuery query) {
        int pn = normalizePageNum(pageNum);
        int ps = normalizePageSize(pageSize);
        FePartnerAuditFindingQuery q = query == null ? new FePartnerAuditFindingQuery() : query;
        return findingRepository.selectPage(pn, ps, q);
    }

    @Override
    public PageResult<FePartnerMonitorAlert> pageAlert(int pageNum, int pageSize, FePartnerMonitorAlertQuery query) {
        int pn = normalizePageNum(pageNum);
        int ps = normalizePageSize(pageSize);
        FePartnerMonitorAlertQuery q = query == null ? new FePartnerMonitorAlertQuery() : query;
        return alertRepository.selectPage(pn, ps, q);
    }

    // ==================== 审核计划 ====================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createPlan(PartnerAuditPlanCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("审核计划信息不能为空");
        }
        List<String> issues = new ArrayList<>();
        if (cmd.getPartnerId() == null) {
            issues.add("请选择伙伴");
        }
        if (!PartnerAuditTypeEnum.isValid(cmd.getType())) {
            issues.add("请选择审核类型");
        }
        if (isBlank(cmd.getScope())) {
            issues.add("请填写审核范围");
        }
        if (isBlank(cmd.getPlannedDate())) {
            issues.add("请选择计划日期");
        }
        if (isBlank(cmd.getAuditor())) {
            issues.add("请填写审核员");
        }
        if (!issues.isEmpty()) {
            throw new ServiceException("审核计划被拦截：" + String.join("；", issues));
        }
        LocalDate now = PortalTradeCalc.today();
        FePartnerAuditPlan entity = new FePartnerAuditPlan()
                .setAuditNo("AUD-" + now.getYear() + "-" + SnowflakeIdUtils.nextIdStr())
                .setPartnerId(cmd.getPartnerId())
                .setType(cmd.getType())
                .setScope(cmd.getScope().trim())
                .setPlannedDate(cmd.getPlannedDate())
                .setAuditor(cmd.getAuditor().trim())
                .setStatus(PartnerAuditStatusEnum.PLANNED.getCode())
                .setVersion(1);
        stampCreate(entity);
        return planRepository.insert(entity);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void startPlan(Long id) {
        FePartnerAuditPlan a = planRepository.selectById(id);
        if (a == null || !PartnerAuditStatusEnum.PLANNED.getCode().equals(a.getStatus())) {
            throw new ServiceException("只有待审核的计划可以启动");
        }
        a.setStatus(PartnerAuditStatusEnum.IN_PROGRESS.getCode());
        a.setActualDate(PortalTradeCalc.formatDate(PortalTradeCalc.today()));
        stampUpdate(a);
        if (planRepository.update(a) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void completePlan(Long id, PartnerAuditCompleteCmd cmd) {
        FePartnerAuditPlan a = planRepository.selectById(id);
        if (a == null || !PartnerAuditStatusEnum.IN_PROGRESS.getCode().equals(a.getStatus())) {
            throw new ServiceException("只有审核中的计划可以完成");
        }
        if (cmd == null) {
            throw new ServiceException("完成信息不能为空");
        }
        List<String> issues = new ArrayList<>();
        if (cmd.getScore() == null || cmd.getScore().compareTo(BigDecimal.ZERO) < 0
                || cmd.getScore().compareTo(SCORE_MAX) > 0) {
            issues.add("请填写 0–100 的审核得分");
        }
        if (isBlank(cmd.getConclusion())) {
            issues.add("请填写审核结论");
        }
        if (!issues.isEmpty()) {
            throw new ServiceException("审核完成被拦截：" + String.join("；", issues));
        }
        a.setStatus(PartnerAuditStatusEnum.COMPLETED.getCode());
        a.setScore(cmd.getScore());
        a.setConclusion(cmd.getConclusion().trim());
        stampUpdate(a);
        if (planRepository.update(a) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void cancelPlan(Long id, String reason) {
        FePartnerAuditPlan a = planRepository.selectById(id);
        if (a == null || PartnerAuditStatusEnum.COMPLETED.getCode().equals(a.getStatus())
                || PartnerAuditStatusEnum.CANCELLED.getCode().equals(a.getStatus())) {
            throw new ServiceException("已完成或已取消的计划不可再取消");
        }
        if (isBlank(reason)) {
            throw new ServiceException("请填写取消原因");
        }
        a.setStatus(PartnerAuditStatusEnum.CANCELLED.getCode());
        a.setCancelReason(reason.trim());
        stampUpdate(a);
        if (planRepository.update(a) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    // ==================== 发现项整改闭环 ====================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String createFinding(PartnerAuditFindingCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("发现项信息不能为空");
        }
        List<String> issues = new ArrayList<>();
        if (cmd.getAuditId() == null) {
            issues.add("请选择所属审核");
        }
        if (!PartnerFindingSeverityEnum.isValid(cmd.getSeverity())) {
            issues.add("请选择发现项严重度");
        }
        if (!PartnerFindingCategoryEnum.isValid(cmd.getCategory())) {
            issues.add("请选择发现项分类");
        }
        if (isBlank(cmd.getDescription())) {
            issues.add("请填写发现项描述");
        }
        if (isBlank(cmd.getOwner())) {
            issues.add("请填写整改责任人");
        }
        if (!issues.isEmpty()) {
            throw new ServiceException("发现项登记被拦截：" + String.join("；", issues));
        }
        FePartnerAuditPlan audit = planRepository.selectById(cmd.getAuditId());
        if (audit == null) {
            throw new ServiceException("发现项登记被拦截：请选择所属审核");
        }
        int days = PartnerFindingSeverityEnum.of(cmd.getSeverity()).getRectifyDays();
        LocalDate now = PortalTradeCalc.today();
        FePartnerAuditFinding entity = new FePartnerAuditFinding()
                .setFindingNo("FND-" + now.getYear() + "-" + SnowflakeIdUtils.nextIdStr())
                .setAuditId(cmd.getAuditId())
                .setPartnerId(audit.getPartnerId())
                .setSeverity(cmd.getSeverity())
                .setCategory(cmd.getCategory())
                .setDescription(cmd.getDescription().trim())
                .setStatus(PartnerFindingStatusEnum.OPEN.getCode())
                .setOwner(cmd.getOwner().trim())
                .setOpenedAt(PortalTradeCalc.formatDate(now))
                .setDueDate(PortalTradeCalc.formatDate(now.plusDays(days)))
                .setVersion(1);
        stampCreate(entity);
        findingRepository.insert(entity);
        return "发现项已登记，整改期限 " + days + " 天";
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void rectifyFinding(Long id, String note) {
        FePartnerAuditFinding f = findingRepository.selectById(id);
        if (f == null || !PartnerFindingStatusEnum.OPEN.getCode().equals(f.getStatus())) {
            throw new ServiceException("只有待整改的发现项可以提交整改");
        }
        if (isBlank(note)) {
            throw new ServiceException("请填写整改措施说明");
        }
        f.setStatus(PartnerFindingStatusEnum.RECTIFYING.getCode());
        f.setRectifyNote(note.trim());
        stampUpdate(f);
        if (findingRepository.update(f) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void verifyFinding(Long id, PartnerAuditVerifyCmd cmd) {
        FePartnerAuditFinding f = findingRepository.selectById(id);
        if (f == null || !PartnerFindingStatusEnum.RECTIFYING.getCode().equals(f.getStatus())) {
            throw new ServiceException("只有整改中的发现项可以验证");
        }
        if (cmd == null) {
            throw new ServiceException("验证信息不能为空");
        }
        List<String> issues = new ArrayList<>();
        if (isBlank(cmd.getVerifier())) {
            issues.add("请填写验证人");
        } else if (cmd.getVerifier().trim().equals(f.getOwner())) {
            issues.add("验证人不能与整改责任人相同（不相容职务分离）");
        }
        if (cmd.getPass() == null) {
            issues.add("请选择验证结论");
        }
        if (!issues.isEmpty()) {
            throw new ServiceException("验证被拦截：" + String.join("；", issues));
        }
        if (Boolean.TRUE.equals(cmd.getPass())) {
            f.setStatus(PartnerFindingStatusEnum.VERIFIED.getCode());
            f.setVerifier(cmd.getVerifier().trim());
            f.setVerifiedAt(PortalTradeCalc.formatDate(PortalTradeCalc.today()));
        } else {
            f.setStatus(PartnerFindingStatusEnum.OPEN.getCode());
            f.setRectifyNote(null);
        }
        stampUpdate(f);
        if (findingRepository.update(f) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void closeFinding(Long id) {
        FePartnerAuditFinding f = findingRepository.selectById(id);
        if (f == null || !PartnerFindingStatusEnum.VERIFIED.getCode().equals(f.getStatus())) {
            throw new ServiceException("只有已验证的发现项可以关闭");
        }
        f.setStatus(PartnerFindingStatusEnum.CLOSED.getCode());
        f.setClosedAt(PortalTradeCalc.formatDate(PortalTradeCalc.today()));
        stampUpdate(f);
        if (findingRepository.update(f) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    // ==================== 监控告警 ====================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void acknowledgeAlert(Long id, String handler) {
        FePartnerMonitorAlert a = alertRepository.selectById(id);
        if (a == null || !PartnerAlertStatusEnum.OPEN.getCode().equals(a.getStatus())) {
            throw new ServiceException("只有待处理的告警可以认领");
        }
        if (isBlank(handler)) {
            throw new ServiceException("请填写认领人");
        }
        a.setStatus(PartnerAlertStatusEnum.ACKNOWLEDGED.getCode());
        a.setHandler(handler.trim());
        stampUpdate(a);
        if (alertRepository.update(a) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void resolveAlert(Long id, PartnerAlertResolveCmd cmd) {
        FePartnerMonitorAlert a = alertRepository.selectById(id);
        if (a == null || PartnerAlertStatusEnum.RESOLVED.getCode().equals(a.getStatus())) {
            throw new ServiceException("已解除的告警不可重复处理");
        }
        if (cmd == null) {
            throw new ServiceException("解除信息不能为空");
        }
        List<String> issues = new ArrayList<>();
        if (isBlank(cmd.getHandler())) {
            issues.add("请填写处理人");
        }
        if (isBlank(cmd.getNote())) {
            issues.add("请填写解除说明");
        }
        if (!issues.isEmpty()) {
            throw new ServiceException("告警解除被拦截：" + String.join("；", issues));
        }
        a.setStatus(PartnerAlertStatusEnum.RESOLVED.getCode());
        a.setHandler(cmd.getHandler().trim());
        a.setResolveNote(cmd.getNote().trim());
        a.setResolvedAt(PortalTradeCalc.formatDate(PortalTradeCalc.today()));
        stampUpdate(a);
        if (alertRepository.update(a) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    // ==================== 内部工具 ====================

    private static boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }

    private static int normalizePageNum(int pageNum) {
        return pageNum <= 0 ? 1 : pageNum;
    }

    private static int normalizePageSize(int pageSize) {
        return pageSize <= 0 ? DEFAULT_PAGE_SIZE : Math.min(pageSize, MAX_PAGE_SIZE);
    }

    private void stampCreate(FePartnerAuditPlan x) {
        x.setDelFlag(FLAG_OFF);
        x.setCreateBy(PartnerAudit.username());
        x.setCreateTime(LocalDateTime.now());
        x.setUpdateBy(PartnerAudit.username());
        x.setUpdateTime(LocalDateTime.now());
    }

    private void stampCreate(FePartnerAuditFinding x) {
        x.setDelFlag(FLAG_OFF);
        x.setCreateBy(PartnerAudit.username());
        x.setCreateTime(LocalDateTime.now());
        x.setUpdateBy(PartnerAudit.username());
        x.setUpdateTime(LocalDateTime.now());
    }

    private void stampUpdate(FePartnerAuditPlan x) {
        x.setUpdateBy(PartnerAudit.username());
        x.setUpdateTime(LocalDateTime.now());
    }

    private void stampUpdate(FePartnerAuditFinding x) {
        x.setUpdateBy(PartnerAudit.username());
        x.setUpdateTime(LocalDateTime.now());
    }

    private void stampUpdate(FePartnerMonitorAlert x) {
        x.setUpdateBy(PartnerAudit.username());
        x.setUpdateTime(LocalDateTime.now());
    }
}