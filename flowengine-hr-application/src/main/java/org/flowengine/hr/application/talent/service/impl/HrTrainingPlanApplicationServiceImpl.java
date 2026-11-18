package org.flowengine.hr.application.talent.service.impl;

import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.json.utils.JsonUtils;
import org.flowengine.hr.application.core.support.HrAudit;
import org.flowengine.hr.application.core.support.HrPages;
import org.flowengine.hr.application.talent.cmd.HrTrainingPlanCmd;
import org.flowengine.hr.application.talent.query.HrTrainingPlanQuery;
import org.flowengine.hr.application.talent.service.HrTrainingPlanApplicationService;
import org.flowengine.hr.domain.common.PageResult;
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
 * 培训计划应用服务实现。
 * 20261117-chenweihua：数据门照 training/plan.vue planFieldsError（L130-139，保存与启用共用口径唯一）——
 * 年度四位整数年份、课程必选且存在、预算非负、适用部门必选；create 置 draft，审批预留恒空；
 * 通用 update/remove 仅 draft 可改/可删（「仅草稿状态可编辑/可删除」），remove 另被报名引用禁删
 * （「计划「name」被 N 条报名引用，禁止删除」）；启用/关闭动作归 T5（启用前复核数据门）。
 * 部门存在性不跨模块查 sys_dept（照 B0 先例）。
 * 留痕裁决（B1/B2 红线一致）：通用 CRUD 无副作用——不自动写 changeLog/联动。
 * 20261117-chenweihua B4-T4：冻结 DTO 无 revision 字段，编辑 revision 回退先读值；乐观锁并发语义保留（WHERE revision，冲突仍抛）。
 */
@Service("hrTrainingPlanApplicationService")
@RequiredArgsConstructor
public class HrTrainingPlanApplicationServiceImpl implements HrTrainingPlanApplicationService {

    private final HrTrainingPlanRepository trainingPlanRepository;
    private final HrCourseRepository courseRepository;
    private final HrTrainingEnrollmentRepository trainingEnrollmentRepository;

    private static final String FLAG_OFF = "0";
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND = "培训计划不存在或已删除";
    private static final String STATUS_DRAFT = "draft";

    @Override
    public PageResult<HrTrainingPlan> page(int pageNum, int pageSize, HrTrainingPlanQuery query) {
        int num = HrPages.num(pageNum);
        int size = HrPages.size(pageSize);
        HrTrainingPlan condition = new HrTrainingPlan();
        if (query != null) {
            condition.setYear(query.getYear());
            condition.setName(query.getName());
            condition.setStatus(query.getStatus());
        }
        PageResult<HrTrainingPlan> result = trainingPlanRepository.selectPage(num, size, condition);
        // 契约 null 归一（T4 跟踪③）：processInstanceId DB null → 出参 ''（审批预留恒空，照 B2 VO 口径）
        result.getRows().forEach(this::normalizeContract);
        return result;
    }

    @Override
    public HrTrainingPlan detail(Long id) {
        return normalizeContract(requireExists(id));
    }

    /** 契约 string 字段 null→'' 同型归一（只读新载实体出参处理，非共享缓存，不回写库） */
    private HrTrainingPlan normalizeContract(HrTrainingPlan plan) {
        if (plan.getProcessInstanceId() == null) {
            plan.setProcessInstanceId("");
        }
        return plan;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(HrTrainingPlanCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("培训计划信息不能为空");
        }
        if (StringUtils.isBlank(cmd.getName())) {
            throw new ServiceException("计划名称必填");
        }
        requireYear(cmd.getYear());
        List<String> courseIds = requireCourses(cmd.getCourseIds());
        requireBudget(cmd.getBudget());
        List<String> scopeDeptIds = requireScope(cmd.getScopeDeptIds());
        LocalDateTime now = LocalDateTime.now();
        String operator = HrAudit.userIdStr();
        HrTrainingPlan entity = new HrTrainingPlan();
        entity.setName(cmd.getName().trim());
        entity.setYear(cmd.getYear());
        entity.setCourseIds(JsonUtils.toJsonString(courseIds));
        entity.setBudget(cmd.getBudget());
        entity.setScopeDeptIds(JsonUtils.toJsonString(scopeDeptIds));
        entity.setStatus(STATUS_DRAFT);
        // 审批预留：对接 Flowable 前恒空（DTO 空串↔null 应用层互映射）
        entity.setProcessInstanceId(null);
        entity.setRemark(cmd.getRemark());
        entity.setDelFlag(FLAG_OFF);
        entity.setRevision(0);
        entity.setCreateBy(operator);
        entity.setCreateTime(now);
        entity.setUpdateBy(operator);
        entity.setUpdateTime(now);
        // 纯 CRUD 不副作用写 changeLog（B1 裁决红线见类注释）：留痕归调用方成对写/T5 专用端点
        return trainingPlanRepository.insert(entity);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(HrTrainingPlanCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("培训计划 id 不能为空");
        }
        HrTrainingPlan exist = requireExists(cmd.getId());
        // 状态门（training/plan.vue resolvePlan）：仅草稿可编辑，启用后冻结防改坏报名组合依据
        if (!STATUS_DRAFT.equals(exist.getStatus())) {
            throw new ServiceException("仅草稿状态可编辑");
        }
        // 先读后改：合并入参与现值后全量重校数据门；不碰 status/processInstanceId
        if (cmd.getName() != null) {
            if (StringUtils.isBlank(cmd.getName())) {
                throw new ServiceException("计划名称必填");
            }
            exist.setName(cmd.getName().trim());
        }
        Integer year = cmd.getYear() != null ? cmd.getYear() : exist.getYear();
        BigDecimal budget = cmd.getBudget() != null ? cmd.getBudget() : exist.getBudget();
        List<String> courseIds = requireCourses(cmd.getCourseIds() != null ? cmd.getCourseIds() : exist.getCourseIds());
        List<String> scopeDeptIds = requireScope(cmd.getScopeDeptIds() != null ? cmd.getScopeDeptIds() : exist.getScopeDeptIds());
        requireYear(year);
        requireBudget(budget);
        exist.setYear(year);
        exist.setBudget(budget);
        exist.setCourseIds(JsonUtils.toJsonString(courseIds));
        exist.setScopeDeptIds(JsonUtils.toJsonString(scopeDeptIds));
        if (cmd.getRemark() != null) {
            exist.setRemark(cmd.getRemark());
        }
        // 20261117-chenweihua B4-T4：冻结 DTO 无 revision 字段，null 回退先读值；WHERE revision 乐观锁并发语义保留（冲突仍抛）
        exist.setRevision(cmd.getRevision() != null ? cmd.getRevision() : exist.getRevision());
        exist.setUpdateBy(HrAudit.userIdStr());
        exist.setUpdateTime(LocalDateTime.now());
        if (trainingPlanRepository.updateById(exist) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void remove(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要删除的培训计划");
        }
        // 状态门+引用禁删先于删（training/plan.vue removePlan）：任一越权即整批拒绝（同一事务零写入）
        for (Long id : ids) {
            HrTrainingPlan exist = requireExists(id);
            if (!STATUS_DRAFT.equals(exist.getStatus())) {
                throw new ServiceException("仅草稿状态可删除");
            }
            int refs = trainingEnrollmentRepository.selectByPlanId(exist.getId()).size();
            if (refs > 0) {
                throw new ServiceException("计划「" + exist.getName() + "」被 " + refs + " 条报名引用，禁止删除");
            }
        }
        trainingPlanRepository.deleteByIds(ids, HrAudit.userIdStr());
    }

    private HrTrainingPlan requireExists(Long id) {
        if (id == null) {
            throw new ServiceException("培训计划 id 不能为空");
        }
        HrTrainingPlan exist = trainingPlanRepository.selectById(id);
        if (exist == null) {
            throw new ServiceException(NOT_FOUND);
        }
        return exist;
    }

    private void requireYear(Integer year) {
        if (year == null || year < 1000 || year > 9999) {
            throw new ServiceException("年度须为四位整数年份");
        }
    }

    /** 课程组合门（planFieldsError：必选非空且逐门存在性） */
    private List<String> requireCourses(String courseIdsJson) {
        List<String> ids = parseIds(courseIdsJson, "计划课程必选", "计划课程须为 JSON 数组文本");
        if (ids.isEmpty()) {
            throw new ServiceException("计划课程必选");
        }
        for (String id : ids) {
            Long courseId = parseLong(id);
            if (courseId == null || courseRepository.selectById(courseId) == null) {
                throw new ServiceException("课程不存在：" + id);
            }
        }
        return ids;
    }

    private void requireBudget(BigDecimal budget) {
        if (budget == null || budget.compareTo(BigDecimal.ZERO) < 0) {
            throw new ServiceException("预算须为非负有效数字");
        }
    }

    /** 适用部门必选门（部门存在性不跨模块查，照 B0） */
    private List<String> requireScope(String scopeJson) {
        List<String> ids = parseIds(scopeJson, "适用部门必选", "适用部门须为 JSON 数组文本");
        if (ids.isEmpty()) {
            throw new ServiceException("适用部门必选");
        }
        return ids;
    }

    private List<String> parseIds(String json, String emptyMessage, String badMessage) {
        if (StringUtils.isBlank(json)) {
            throw new ServiceException(emptyMessage);
        }
        if (!JsonUtils.isJsonArray(json)) {
            throw new ServiceException(badMessage);
        }
        List<String> ids;
        try {
            ids = JsonUtils.parseArray(json, String.class);
        } catch (Exception e) {
            throw new ServiceException(badMessage);
        }
        return ids == null ? List.of() : ids;
    }

    private Long parseLong(String raw) {
        try {
            return Long.valueOf(raw.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
