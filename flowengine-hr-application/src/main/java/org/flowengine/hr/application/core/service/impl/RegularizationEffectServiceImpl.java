package org.flowengine.hr.application.core.service.impl;

import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.hr.application.core.cmd.HrChangeLogCmd;
import org.flowengine.hr.application.core.service.HrChangeLogService;
import org.flowengine.hr.application.core.service.RegularizationEffectService;
import org.flowengine.hr.application.core.support.HrAudit;
import org.flowengine.hr.application.core.support.HrMasks;
import org.flowengine.hr.application.core.support.HrSalaries;
import org.flowengine.hr.domain.core.entity.HrRegularization;
import org.flowengine.hr.domain.core.entity.HrSalaryHistory;
import org.flowengine.hr.domain.core.projection.HrEmployeeView;
import org.flowengine.hr.domain.core.repository.HrEmployeeExtensionRepository;
import org.flowengine.hr.domain.core.repository.HrEmployeeProjectionRepository;
import org.flowengine.hr.domain.core.repository.HrRegularizationRepository;
import org.flowengine.hr.domain.core.repository.HrSalaryHistoryRepository;
import org.flowengine.system.domain.bo.SysUserBo;
import org.flowengine.system.service.ISysUserService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Objects;

/**
 * 转正生效联动服务实现（前端 hr-effects.ts effectRegularization 同语义，单事务原子写入）。
 * 20261117-chenweihua：幂等短路最先 → 状态门 → 员工存在 → 仅试用期可转正（R37，跨单重复生效拒绝，
 * 零写入）；formalDate 空值兜底今天（前端 regularDate || today 同口径）并回填单据。
 * empStatus 无落库列 —— 投影按「存在生效转正单」派生 regular，生效即自动转正式。
 * 职级写 extension.job_level_id；调薪写 hr_salary_history（>0 才写，前端同口径），
 * 薪资留痕前后值写入侧掩码（R49）。sys_user.formal_date 同步更新保持系统主数据一致。
 *
 * <p>审批预留（需求 §9，Flowable 挂点）：审批接入后在此发起流程，审批回调驱动 effect；
 * B0 走「直接生效」路径，process_instance_id 恒空，不引 Flowable 依赖。
 */
@Service("regularizationEffectService")
@RequiredArgsConstructor
public class RegularizationEffectServiceImpl implements RegularizationEffectService {

    private final HrRegularizationRepository regularizationRepository;
    private final HrEmployeeProjectionRepository projectionRepository;
    private final HrEmployeeExtensionRepository extensionRepository;
    private final HrSalaryHistoryRepository salaryHistoryRepository;
    private final HrChangeLogService changeLogService;
    private final ISysUserService sysUserService;

    private static final String DOC_APPROVED = "approved";
    private static final String DOC_EFFECTED = "effected";
    private static final String FLAG_OFF = "0";
    private static final String STATUS_PROBATION = "probation";
    private static final String STATUS_REGULAR = "regular";
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void effect(Long regularizationId) {
        if (regularizationId == null) {
            throw new ServiceException("转正单 id 不能为空");
        }
        HrRegularization doc = regularizationRepository.selectById(regularizationId);
        if (doc == null) {
            throw new ServiceException("转正单不存在或已删除");
        }
        if (DOC_EFFECTED.equals(doc.getApprovalStatus())) {
            return;
        }
        if (!DOC_APPROVED.equals(doc.getApprovalStatus())) {
            throw new ServiceException("仅已审批通过的转正单可生效");
        }
        Long userId = doc.getUserId();
        sysUserService.checkUserAllowed(userId);
        HrEmployeeView emp = projectionRepository.selectEmployeeByUserId(userId);
        if (emp == null) {
            throw new ServiceException("员工不存在");
        }
        // R37：仅试用期员工可转正（已经由其他单转正/已离职在此拒绝，零写入）
        if (!STATUS_PROBATION.equals(emp.getEmpStatus())) {
            throw new ServiceException("仅试用期员工可转正");
        }
        LocalDate formalDate = doc.getRegularDate() != null ? doc.getRegularDate() : LocalDate.now();
        String sourceDoc = String.valueOf(doc.getId());
        LocalDateTime now = LocalDateTime.now();
        String operator = HrAudit.userIdStr();

        // 留痕先写（R49 全字段回放）；updateUser 内部会预热缓存，后置失败回滚会留幻影 —— T4 调序纪律
        appendLog(userId, emp.getNickName(), "empStatus", emp.getEmpStatus(), STATUS_REGULAR, sourceDoc);
        appendLog(userId, emp.getNickName(), "formalDate", str(emp.getFormalDate()), str(formalDate), sourceDoc);
        boolean levelChanged = doc.getNewLevelId() != null && !doc.getNewLevelId().equals(emp.getLevelId());
        if (levelChanged) {
            appendLog(userId, emp.getNickName(), "levelId", str(emp.getLevelId()), str(doc.getNewLevelId()), sourceDoc);
        }
        BigDecimal latestSalary = HrSalaries.latestSalary(salaryHistoryRepository.selectByUserId(userId));
        boolean salaryChanged = doc.getNewSalary() != null && doc.getNewSalary().compareTo(BigDecimal.ZERO) > 0;
        if (salaryChanged) {
            appendLog(userId, emp.getNickName(), "salary",
                    HrMasks.salary(latestSalary), HrMasks.salary(doc.getNewSalary()), sourceDoc);
        }

        // 职级：extension.job_level_id（存量用户无扩展行时回退建档；转正不动主岗，primary_post_id 留空走投影回退）
        if (levelChanged) {
            if (extensionRepository.updateJobLevel(userId, doc.getNewLevelId(), operator) == 0) {
                extensionRepository.insertHireInfo(userId, doc.getNewLevelId(), null, null, null, operator);
            }
        }
        // 调薪：薪资沿革只增不改（定薪档案/薪资版本 B2 建表后补挂点）
        if (salaryChanged) {
            HrSalaryHistory history = new HrSalaryHistory();
            history.setUserId(userId);
            history.setEffectDate(formalDate);
            history.setSalary(doc.getNewSalary());
            history.setSourceDoc(sourceDoc);
            history.setDelFlag(FLAG_OFF);
            history.setRevision(0);
            history.setCreateBy(operator);
            history.setCreateTime(now);
            history.setUpdateBy(operator);
            history.setUpdateTime(now);
            salaryHistoryRepository.append(history);
        }
        // sys_user.formal_date 同步（主数据一致；bo 仅携带 userId+formalDate，NOT_NULL 策略不碰其余列，
        // roleIds/postIds 为空时 insertUserRole/insertUserPost 直接短路，不清关联）
        SysUserBo bo = new SysUserBo();
        bo.setUserId(userId);
        bo.setFormalDate(java.sql.Date.valueOf(formalDate));
        if (sysUserService.updateUser(bo) == 0) {
            throw new ServiceException("转正生效失败：更新转正日期未成功");
        }

        // 回写转正单：effected + 转正日期兜底回填
        doc.setApprovalStatus(DOC_EFFECTED);
        doc.setRegularDate(formalDate);
        doc.setUpdateBy(operator);
        doc.setUpdateTime(now);
        if (regularizationRepository.updateById(doc) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    private void appendLog(Long userId, String entityName, String field, String before, String after, String sourceDoc) {
        HrChangeLogCmd log = new HrChangeLogCmd();
        log.setEntity("employee");
        log.setEntityId(userId);
        log.setEntityName(entityName);
        log.setField(field);
        log.setBefore(before);
        log.setAfter(after);
        log.setSourceDoc(sourceDoc);
        changeLogService.append(log);
    }

    private String str(Object value) {
        return Objects.toString(value, "");
    }
}