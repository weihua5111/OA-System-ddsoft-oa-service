package org.flowengine.hr.application.talent.service.impl;

import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.json.utils.JsonUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.hr.application.core.cmd.HrChangeLogCmd;
import org.flowengine.hr.application.core.service.HrChangeLogService;
import org.flowengine.hr.application.core.support.HrAudit;
import org.flowengine.hr.application.core.support.HrPages;
import org.flowengine.hr.application.core.support.HrPermissionGate;
import org.flowengine.hr.application.talent.cmd.HrTrainingEnrollmentCmd;
import org.flowengine.hr.application.talent.query.HrTrainingEnrollmentQuery;
import org.flowengine.hr.application.talent.service.HrTrainingEnrollmentApplicationService;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.core.projection.HrEmployeeView;
import org.flowengine.hr.domain.core.repository.HrEmployeeProjectionRepository;
import org.flowengine.hr.domain.talent.entity.HrCourse;
import org.flowengine.hr.domain.talent.entity.HrTrainingEnrollment;
import org.flowengine.hr.domain.talent.entity.HrTrainingPlan;
import org.flowengine.hr.domain.talent.repository.HrCourseRepository;
import org.flowengine.hr.domain.talent.repository.HrTrainingEnrollmentRepository;
import org.flowengine.hr.domain.talent.repository.HrTrainingPlanRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 培训报名应用服务实现。
 * 20261117-chenweihua：报名门照 enrollment.vue resolveEnroll（L145-169）逐门——仅启用中计划可报名/
 * 课程属计划组合/员工在职（regular/probation）/落计划适用部门/三键 (planId,courseId,userId) 非取消态
 * 防重（「该员工已报名此课程，请勿重复报名」；uk_hr_training_enrollment 部分唯一索引库级兜底，
 * 并发窗口由库级唯一索引拒绝——T2 口径）/名额校验。
 *
 * <p>名额口径裁决（需求说明「plan.capacity」措辞差异）：冻结 DTO HrTrainingPlan 与 schema 均无 capacity
 * 字段（不臆造字段纪律），enrollment.vue 头注释冻结演示口径「每计划每课程 10 人（非取消报名计数），
 * 满员拒，真实名额待后端计划字段接入」——本层以 COURSE_CAPACITY=10 常量承接（occupiedOf 同口径，
 * 取消即释放），真实名额字段接入后改读计划列。
 *
 * <p>update 状态机（enrollment.vue signIn/saveComplete/cancelEnroll）：enrolled→attended 签到 /
 * attended→completed 完成登记（completeError：成绩 0~100、学分非负、证书必传；员工存在门）/
 * enrolled→cancelled 取消释放名额；同状态仅 remark 可改；planId/courseId/userId 不可迁移。
 * completed 学分档案沉淀与 creditsSum 联动归 T5（TalentRules.creditsSum 消费于档案联动）。
 * remove 已完成报名禁删（学分档案依据；前端无删除入口只有取消，保守守卫备案见报告）。
 * 留痕裁决（B1/B2 红线一致）：通用 CRUD 无副作用——不自动写 changeLog/联动。
 *
 * <p>B3-T5 挂点（后续阶段补，不在本次建表/接线）：
 * - 学分聚合：TalentRules.creditsSum 只计 completed 报名学分，供门户 my-training（B4）聚合消费；
 * - 档案培训记录：完成登记（attended→completed）后应沉淀 hr_training_record 档案培训记录，
 *   该表未建（schema 冻结不臆造），此处注释预留——建表后在完成登记分支补档案写入；
 * - 自助取消：cancel 专用端点已落地（本人或 TRN_EDIT 维护权，enrolled→cancelled 释放名额）。
 * 20261117-chenweihua B4-T4：冻结 DTO 无 revision 字段，编辑 revision 回退先读值；乐观锁并发语义保留（WHERE revision，冲突仍抛）。
 */
@Service("hrTrainingEnrollmentApplicationService")
@RequiredArgsConstructor
public class HrTrainingEnrollmentApplicationServiceImpl implements HrTrainingEnrollmentApplicationService {

    private final HrTrainingEnrollmentRepository trainingEnrollmentRepository;
    private final HrTrainingPlanRepository trainingPlanRepository;
    private final HrEmployeeProjectionRepository employeeProjectionRepository;
    private final HrCourseRepository courseRepository;
    private final HrChangeLogService changeLogService;
    private final HrPermissionGate permissionGate;

    private static final String FLAG_OFF = "0";
    private static final String EMPTY_JSON_ARRAY = "[]";
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND = "报名记录不存在或已删除";
    private static final String STATUS_ENROLLED = "enrolled";
    private static final String STATUS_ATTENDED = "attended";
    private static final String STATUS_COMPLETED = "completed";
    private static final String STATUS_CANCELLED = "cancelled";
    private static final List<String> STATUSES = List.of(STATUS_ENROLLED, STATUS_ATTENDED, STATUS_COMPLETED, STATUS_CANCELLED);
    private static final String STATUS_REGULAR = "regular";
    private static final String STATUS_PROBATION = "probation";
    private static final BigDecimal HUNDRED = new BigDecimal("100");
    /**
     * 名额演示口径常量（enrollment.vue COURSE_CAPACITY L54：DTO 冻结无名额字段，
     * 每计划每课程 10 人非取消计数；真实名额待后端计划字段接入——见类注释裁决）。
     */
    private static final int COURSE_CAPACITY = 10;

    @Override
    public PageResult<HrTrainingEnrollment> page(int pageNum, int pageSize, HrTrainingEnrollmentQuery query) {
        int num = HrPages.num(pageNum);
        int size = HrPages.size(pageSize);
        HrTrainingEnrollment condition = new HrTrainingEnrollment();
        if (query != null) {
            condition.setPlanId(query.getPlanId());
            condition.setCourseId(query.getCourseId());
            condition.setUserId(query.getUserId());
            condition.setStatus(query.getStatus());
        }
        return trainingEnrollmentRepository.selectPage(num, size, condition);
    }

    @Override
    public HrTrainingEnrollment detail(Long id) {
        return requireExists(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(HrTrainingEnrollmentCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("报名信息不能为空");
        }
        // 报名逐门校验（resolveEnroll 顺序逐字）：计划启用/课程归属/员工在职/适用部门/去重/名额
        HrTrainingPlan plan = cmd.getPlanId() == null ? null : trainingPlanRepository.selectById(cmd.getPlanId());
        if (plan == null || !"active".equals(plan.getStatus())) {
            throw new ServiceException("仅启用中计划可报名");
        }
        if (cmd.getCourseId() == null || !parseIds(plan.getCourseIds()).contains(String.valueOf(cmd.getCourseId()))) {
            throw new ServiceException("课程不在计划课程组合内");
        }
        if (cmd.getUserId() == null) {
            throw new ServiceException("请选择报名员工");
        }
        HrEmployeeView emp = employeeProjectionRepository.selectEmployeeByUserId(cmd.getUserId());
        if (emp == null || (!STATUS_REGULAR.equals(emp.getEmpStatus()) && !STATUS_PROBATION.equals(emp.getEmpStatus()))) {
            throw new ServiceException("员工不存在或不在职");
        }
        if (!parseIds(plan.getScopeDeptIds()).contains(String.valueOf(emp.getDeptId()))) {
            throw new ServiceException("员工不在计划适用部门范围");
        }
        List<HrTrainingEnrollment> planEnrollments = trainingEnrollmentRepository.selectByPlanId(plan.getId());
        // 三键防重（同人同计划同课程，取消不占——cancelled 可重新报名；库级部分唯一索引兜底并发）
        for (HrTrainingEnrollment e : planEnrollments) {
            if (cmd.getCourseId().equals(e.getCourseId()) && cmd.getUserId().equals(e.getUserId())
                    && !STATUS_CANCELLED.equals(e.getStatus())) {
                throw new ServiceException("该员工已报名此课程，请勿重复报名");
            }
        }
        // 名额校验（occupiedOf：每计划每课程非取消报名计数，满员拒）
        long occupied = planEnrollments.stream()
                .filter(e -> cmd.getCourseId().equals(e.getCourseId()) && !STATUS_CANCELLED.equals(e.getStatus()))
                .count();
        if (occupied >= COURSE_CAPACITY) {
            throw new ServiceException("课程名额已满（" + COURSE_CAPACITY + " 人），无法报名");
        }
        LocalDateTime now = LocalDateTime.now();
        String operator = HrAudit.userIdStr();
        HrTrainingEnrollment entity = new HrTrainingEnrollment();
        entity.setPlanId(plan.getId());
        entity.setCourseId(cmd.getCourseId());
        entity.setUserId(cmd.getUserId());
        // 报名初始态服务端置位（resolveEnroll：enrolled/score=0/credits=0/certificate=[]，不接受入参）
        entity.setStatus(STATUS_ENROLLED);
        entity.setScore(BigDecimal.ZERO);
        entity.setCredits(BigDecimal.ZERO);
        entity.setCertificate(EMPTY_JSON_ARRAY);
        entity.setRemark(cmd.getRemark());
        entity.setDelFlag(FLAG_OFF);
        entity.setRevision(0);
        entity.setCreateBy(operator);
        entity.setCreateTime(now);
        entity.setUpdateBy(operator);
        entity.setUpdateTime(now);
        // 纯 CRUD 不副作用写 changeLog（B1 裁决红线见类注释）：档案沉淀/creditsSum 联动归 T5
        return trainingEnrollmentRepository.insert(entity);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(HrTrainingEnrollmentCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("报名记录 id 不能为空");
        }
        HrTrainingEnrollment exist = requireExists(cmd.getId());
        String target = StringUtils.isNotBlank(cmd.getStatus()) ? cmd.getStatus() : exist.getStatus();
        if (!STATUSES.contains(target)) {
            throw new ServiceException("报名状态非法，应为 enrolled/attended/completed/cancelled");
        }
        // 先读后改：不碰 planId/courseId/userId（归属三元组不可迁移，照 B0 防护）
        if (target.equals(exist.getStatus())) {
            // 同状态：仅 remark 可改（成绩/学分/证书必须走完成登记状态门），下方统一落 remark
        } else if (STATUS_ATTENDED.equals(target)) {
            // 签到门（signIn：仅已报名状态可签到）
            if (!STATUS_ENROLLED.equals(exist.getStatus())) {
                throw new ServiceException("仅已报名状态可签到");
            }
            exist.setStatus(STATUS_ATTENDED);
        } else if (STATUS_COMPLETED.equals(target)) {
            // 完成登记门（saveComplete：仅已签到状态可完成登记 + completeError 数据门 + 员工存在门）
            if (!STATUS_ATTENDED.equals(exist.getStatus())) {
                throw new ServiceException("仅已签到状态可完成登记");
            }
            BigDecimal score = cmd.getScore();
            if (score == null || score.compareTo(BigDecimal.ZERO) < 0 || score.compareTo(HUNDRED) > 0) {
                throw new ServiceException("成绩须为 0~100 的有效数字");
            }
            BigDecimal credits = cmd.getCredits();
            if (credits == null || credits.compareTo(BigDecimal.ZERO) < 0) {
                throw new ServiceException("学分须为非负有效数字");
            }
            exist.setCertificate(requireCertificate(cmd.getCertificate()));
            if (employeeProjectionRepository.selectEmployeeByUserId(exist.getUserId()) == null) {
                throw new ServiceException("员工不存在，无法沉淀档案");
            }
            exist.setScore(score);
            exist.setCredits(credits);
            exist.setStatus(STATUS_COMPLETED);
        } else if (STATUS_CANCELLED.equals(target)) {
            // 取消门（cancelEnroll：仅已报名状态可取消，取消即释放名额）
            if (!STATUS_ENROLLED.equals(exist.getStatus())) {
                throw new ServiceException("仅已报名状态可取消");
            }
            exist.setStatus(STATUS_CANCELLED);
        } else {
            // enrolled 回退等其余组合一律拒绝：状态机只进不退（取消后重报走新建）
            throw new ServiceException("报名状态流转非法");
        }
        if (cmd.getRemark() != null) {
            exist.setRemark(cmd.getRemark());
        }
        // 20261117-chenweihua B4-T4：冻结 DTO 无 revision 字段，null 回退先读值；WHERE revision 乐观锁并发语义保留（冲突仍抛）
        exist.setRevision(cmd.getRevision() != null ? cmd.getRevision() : exist.getRevision());
        exist.setUpdateBy(HrAudit.userIdStr());
        exist.setUpdateTime(LocalDateTime.now());
        if (trainingEnrollmentRepository.updateById(exist) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void cancel(Long id) {
        HrTrainingEnrollment exist = requireExists(id);
        // 授权先于幂等（R1 Minor-1）：本人校验（enrollment.vue canCancel：维护权 || 本人已报名单；
        // R31 服务端最终裁决）——非本人无维护权先拒，防探测他人 cancelled 状态
        Long self = currentUserId();
        boolean owner = self != null && self.equals(exist.getUserId());
        if (!owner && !permissionGate.has(HrPermissionGate.TRN_EDIT)) {
            throw new ServiceException("无培训编辑权限");
        }
        // 幂等短路（需求说明）：已取消零写入（名额已释放，三键索引排除 cancelled 可重新报名）
        if (STATUS_CANCELLED.equals(exist.getStatus())) {
            return;
        }
        // 状态门（cancelEnroll：仅已报名状态可取消，取消即释放名额）
        if (!STATUS_ENROLLED.equals(exist.getStatus())) {
            throw new ServiceException("仅已报名状态可取消");
        }
        exist.setStatus(STATUS_CANCELLED);
        exist.setUpdateBy(HrAudit.userIdStr());
        exist.setUpdateTime(LocalDateTime.now());
        if (trainingEnrollmentRepository.updateById(exist) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
        // 留痕（专用端点写，enrollment.vue logEnroll field=取消报名；无薪资不掩码）
        HrChangeLogCmd log = new HrChangeLogCmd();
        log.setEntity("trainingEnrollment");
        log.setEntityId(exist.getId());
        log.setEntityName(enrollName(exist));
        log.setField("取消报名");
        log.setBefore("已报名");
        log.setAfter("已取消");
        changeLogService.append(log);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void remove(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要删除的报名记录");
        }
        // 保守守卫（前端无删除入口只有取消，本层备案）：已完成报名是学分档案依据，禁删
        for (Long id : ids) {
            HrTrainingEnrollment exist = requireExists(id);
            if (STATUS_COMPLETED.equals(exist.getStatus())) {
                throw new ServiceException("已完成的报名禁止删除（学分档案依据）");
            }
        }
        trainingEnrollmentRepository.deleteByIds(ids, HrAudit.userIdStr());
    }

    private HrTrainingEnrollment requireExists(Long id) {
        if (id == null) {
            throw new ServiceException("报名记录 id 不能为空");
        }
        HrTrainingEnrollment exist = trainingEnrollmentRepository.selectById(id);
        if (exist == null) {
            throw new ServiceException(NOT_FOUND);
        }
        return exist;
    }

    /** 登录人 userId（无登录态返回 null——非本人且无维护权即拒，照 PayrollRunServiceImpl 先例） */
    private Long currentUserId() {
        try {
            return LoginHelper.getUserId();
        } catch (Exception e) {
            return null;
        }
    }

    /** 留痕展示名（enrollment.vue logEnroll：员工名 + 课程名；缺失兜底 id） */
    private String enrollName(HrTrainingEnrollment e) {
        HrEmployeeView emp = employeeProjectionRepository.selectEmployeeByUserId(e.getUserId());
        String userName = emp == null || StringUtils.isBlank(emp.getNickName())
                ? String.valueOf(e.getUserId()) : emp.getNickName();
        HrCourse course = e.getCourseId() == null ? null : courseRepository.selectById(e.getCourseId());
        String courseName = course == null ? String.valueOf(e.getCourseId()) : course.getName();
        return userName + " " + courseName;
    }

    /** 证书必传门（completeError：certificate 非空数组），归一化回写 */
    private String requireCertificate(String certificateJson) {
        if (StringUtils.isBlank(certificateJson) || !JsonUtils.isJsonArray(certificateJson)) {
            throw new ServiceException("证书附件必传");
        }
        List<Object> rows = JsonUtils.parseArray(certificateJson, Object.class);
        if (rows == null || rows.isEmpty()) {
            throw new ServiceException("证书附件必传");
        }
        return certificateJson;
    }

    private List<String> parseIds(String json) {
        if (StringUtils.isBlank(json) || !JsonUtils.isJsonArray(json)) {
            return List.of();
        }
        List<String> ids = JsonUtils.parseArray(json, String.class);
        return ids == null ? List.of() : ids;
    }
}
