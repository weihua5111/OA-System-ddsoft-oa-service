package org.flowengine.hr.application.core.service.impl;

import cn.hutool.crypto.digest.BCrypt;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.hr.application.core.cmd.HrChangeLogCmd;
import org.flowengine.hr.application.core.service.HrChangeLogService;
import org.flowengine.hr.application.core.service.OnboardingEffectService;
import org.flowengine.hr.application.core.support.HrAudit;
import org.flowengine.hr.application.core.support.HrEmployeeNoGenerator;
import org.flowengine.hr.domain.core.entity.HrContract;
import org.flowengine.hr.domain.core.entity.HrOnboarding;
import org.flowengine.hr.domain.core.entity.HrSalaryHistory;
import org.flowengine.hr.domain.core.repository.HrContractRepository;
import org.flowengine.hr.domain.core.repository.HrEmployeeExtensionRepository;
import org.flowengine.hr.domain.core.repository.HrEmployeeProjectionRepository;
import org.flowengine.hr.domain.core.repository.HrOnboardingRepository;
import org.flowengine.hr.domain.core.repository.HrSalaryHistoryRepository;
import org.flowengine.system.domain.bo.SysUserBo;
import org.flowengine.system.service.ISysConfigService;
import org.flowengine.system.service.ISysUserService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 入职生效联动服务实现（前端 onboarding-effect.ts effectOnboarding 同语义，单事务原子写入）。
 * 20261117-chenweihua：前置校验全部先于写入（状态门/入职日期必填/工号唯一/账号手机唯一），
 * 冲突/失败零写入；幂等短路最先（已 effected 直接返回）。
 *
 * <p>审批预留（需求 §9，Flowable 挂点）：审批接入后在此发起流程，审批回调驱动 effect；
 * B0 走「直接生效」路径 —— approved 态由 hr:core:approve 权限点经单据 action 端点手动标记，
 * process_instance_id 恒空，不引 Flowable 依赖。
 *
 * <p>账号策略（FR-CORE-11「初始账号策略与系统一致」）：前端演示不建登录账号（无账号规则可照抄），
 * 后端取 userName=手机号（空则工号），初始密码=BCrypt(sys.user.initPassword)（照系统用户导入同口径）；
 * 不分配角色（与演示一致，角色由系统管理域后续授予）。
 *
 * <p>挂点（后续阶段补，不在 B0 建表/接线）：
 * - 定薪档案：B2 薪酬域建表后在此写入定薪档案（当前只写 hr_salary_history 薪资沿革，前端同口径）；
 * - 考勤组分配：考勤域后端接入后在此分配默认考勤组（FR-CORE-11）。
 */
@Service("onboardingEffectService")
@RequiredArgsConstructor
public class OnboardingEffectServiceImpl implements OnboardingEffectService {

    private final HrOnboardingRepository onboardingRepository;
    private final HrContractRepository contractRepository;
    private final HrSalaryHistoryRepository salaryHistoryRepository;
    private final HrEmployeeExtensionRepository extensionRepository;
    private final HrEmployeeProjectionRepository projectionRepository;
    private final HrEmployeeNoGenerator employeeNoGenerator;
    private final HrChangeLogService changeLogService;
    private final ISysUserService sysUserService;
    private final ISysConfigService sysConfigService;

    private static final String DOC_APPROVED = "approved";
    private static final String DOC_EFFECTED = "effected";
    private static final String FLAG_OFF = "0";
    private static final String STATUS_NORMAL = "0";
    private static final String SEX_UNKNOWN = "2";
    private static final String CONTRACT_TYPE_LABOR = "劳动合同";
    private static final String CONTRACT_ACTIVE = "active";
    private static final String INIT_PASSWORD_KEY = "sys.user.initPassword";
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    /** 首份劳动合同期限：36 个月（前端 effectOnboarding addMonths(entryDate, 36) 同口径） */
    private static final int FIRST_CONTRACT_MONTHS = 36;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void effect(Long onboardingId) {
        if (onboardingId == null) {
            throw new ServiceException("入职单 id 不能为空");
        }
        HrOnboarding doc = onboardingRepository.selectById(onboardingId);
        if (doc == null) {
            throw new ServiceException("入职单不存在或已删除");
        }
        // 幂等短路最先：已生效单不受后续校验影响（前端同口径）
        if (DOC_EFFECTED.equals(doc.getApprovalStatus())) {
            return;
        }
        if (!DOC_APPROVED.equals(doc.getApprovalStatus())) {
            throw new ServiceException("仅已审批通过的入职单可生效");
        }
        // R34：计划入职日期是建档/合同期锚点，空值前置拒绝，不产生半截数据
        LocalDate entryDate = doc.getPlannedEntryDate();
        if (entryDate == null) {
            throw new ServiceException("计划入职日期必填");
        }
        // 工号：手工指定优先，否则按入职年份自动取号（生成器内部查存在递增重试）
        String employeeNo = StringUtils.isNotBlank(doc.getEmployeeNo())
                ? doc.getEmployeeNo().trim()
                : employeeNoGenerator.nextEmployeeNo(entryDate.getYear());
        if (projectionRepository.existsEmployeeNo(employeeNo)) {
            throw new ServiceException("工号冲突：" + employeeNo);
        }
        // 账号策略：手机号优先，空则工号；唯一性前置校验（照系统新增用户口径）
        String userName = StringUtils.isNotBlank(doc.getPhone()) ? doc.getPhone().trim() : employeeNo;
        SysUserBo bo = new SysUserBo();
        bo.setUserName(userName);
        if (!sysUserService.checkUserNameUnique(bo)) {
            throw new ServiceException("登录账号已存在：" + userName);
        }
        if (StringUtils.isNotBlank(doc.getPhone())) {
            bo.setPhonenumber(doc.getPhone().trim());
            if (!sysUserService.checkPhoneUnique(bo)) {
                throw new ServiceException("手机号码已存在：" + doc.getPhone());
            }
        }

        LocalDateTime now = LocalDateTime.now();
        String operator = HrAudit.userIdStr();
        String operatorName = HrAudit.nickName();

        // 1. 创建 sys_user（主数据真源；employeeNo/entryDate 随 insertUser 落 sys_user 本列）
        bo.setNickName(doc.getName());
        bo.setSex(SEX_UNKNOWN);
        bo.setStatus(STATUS_NORMAL);
        bo.setDeptId(doc.getDeptId());
        bo.setEmployeeNo(employeeNo);
        bo.setEntryDate(java.sql.Date.valueOf(entryDate));
        bo.setPassword(BCrypt.hashpw(sysConfigService.selectConfigByKey(INIT_PASSWORD_KEY)));
        if (doc.getPostId() != null) {
            bo.setPostIds(new Long[]{doc.getPostId()});
        }
        if (sysUserService.insertUser(bo) == 0 || bo.getUserId() == null) {
            throw new ServiceException("入职建档失败：创建账号未成功");
        }
        Long userId = bo.getUserId();

        // 2. extension 四列（hire_date/job_level_id/bank_card/primary_post_id；bank_card 入职为空档案维护补；
        //    primary_post_id=入职岗位，主岗真源承载 —— 修复轮 R1 裁决）
        extensionRepository.insertHireInfo(userId, doc.getLevelId(), entryDate, null, doc.getPostId(), operator);

        // 3. 首份劳动合同（前端 effectOnboarding 合同段同口径：劳动合同/首签/36 个月月末钳制）
        HrContract contract = new HrContract();
        contract.setUserId(userId);
        contract.setType(CONTRACT_TYPE_LABOR);
        contract.setSignDate(entryDate);
        contract.setStartDate(entryDate);
        contract.setEndDate(entryDate.plusMonths(FIRST_CONTRACT_MONTHS));
        contract.setSignTimes(1);
        contract.setContractStatus(CONTRACT_ACTIVE);
        contract.setAttachments("[]");
        contract.setApprovalStatus(DOC_EFFECTED);
        contract.setApprovedBy(operatorName);
        contract.setApprovedTime(now);
        contract.setDelFlag(FLAG_OFF);
        contract.setRevision(0);
        contract.setCreateBy(operator);
        contract.setCreateTime(now);
        contract.setUpdateBy(operator);
        contract.setUpdateTime(now);
        contractRepository.insert(contract);

        // 4. 薪资沿革（入职定薪；前端 salaryHistory.push 同口径。定薪档案 B2 建表后补 —— 见类头挂点）
        if (doc.getSalary() != null) {
            appendSalaryHistory(userId, entryDate, doc.getSalary(), String.valueOf(doc.getId()), operator, now);
        }

        // 5. 留痕（前端「入职建档」字段同口径）
        HrChangeLogCmd log = new HrChangeLogCmd();
        log.setEntity("employee");
        log.setEntityId(userId);
        log.setEntityName(doc.getName());
        log.setField("入职建档");
        log.setBefore("");
        log.setAfter(employeeNo);
        log.setSourceDoc(String.valueOf(doc.getId()));
        changeLogService.append(log);

        // 6. 回写入职单：effected + 工号回填（档案时间线按工号关联入职单，T10 契约）+ user_id
        doc.setApprovalStatus(DOC_EFFECTED);
        doc.setEmployeeNo(employeeNo);
        doc.setUserId(userId);
        doc.setUpdateBy(operator);
        doc.setUpdateTime(now);
        if (onboardingRepository.updateById(doc) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    private void appendSalaryHistory(Long userId, LocalDate effectDate, java.math.BigDecimal salary,
                                     String sourceDoc, String operator, LocalDateTime now) {
        HrSalaryHistory history = new HrSalaryHistory();
        history.setUserId(userId);
        history.setEffectDate(effectDate);
        history.setSalary(salary);
        history.setSourceDoc(sourceDoc);
        history.setDelFlag(FLAG_OFF);
        history.setRevision(0);
        history.setCreateBy(operator);
        history.setCreateTime(now);
        history.setUpdateBy(operator);
        history.setUpdateTime(now);
        salaryHistoryRepository.append(history);
    }
}