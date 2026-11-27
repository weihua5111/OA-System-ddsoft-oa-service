package org.flowengine.hr.application.talent.service.impl;

import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.json.utils.JsonUtils;
import org.flowengine.hr.application.core.support.HrAudit;
import org.flowengine.hr.application.core.support.HrPages;
import org.flowengine.hr.application.talent.cmd.HrCourseCmd;
import org.flowengine.hr.application.talent.query.HrCourseQuery;
import org.flowengine.hr.application.talent.service.HrCourseApplicationService;
import org.flowengine.hr.domain.common.PageResult;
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
import java.util.ArrayList;
import java.util.List;

/**
 * 培训课程应用服务实现。
 * 20261117-chenweihua：字段门照 course.vue courseFieldsError（类别白名单 通用/专业/管理、
 * 名称全库唯一排除自身、课时>0、学分非负，null 先拦防 Number(null)=0 伪装合法）。
 * remove 被培训计划或报名引用禁删（removeCourse：「课程「name」被 X 个计划、Y 条报名引用，禁止删除」
 * ——删掉会让计划组合与培训记录失去课程依据，salary-structure 引用禁删先例）；
 * 计划引用计数扫描 courseIds JSON 整块（仓储无课程维度过滤，演示量级计划数；不改仓储——需求说明禁改）。
 * 留痕裁决（B1/B2 红线一致）：通用 CRUD 无副作用——不自动写 changeLog/联动。
 * 20261117-chenweihua B4-T4：冻结 DTO 无 revision 字段，编辑 revision 回退先读值；乐观锁并发语义保留（WHERE revision，冲突仍抛）。
 */
@Service("hrCourseApplicationService")
@RequiredArgsConstructor
public class HrCourseApplicationServiceImpl implements HrCourseApplicationService {

    private final HrCourseRepository courseRepository;
    private final HrTrainingPlanRepository trainingPlanRepository;
    private final HrTrainingEnrollmentRepository trainingEnrollmentRepository;

    private static final String FLAG_OFF = "0";
    private static final String EMPTY_JSON_ARRAY = "[]";
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND = "课程不存在或已删除";
    /** 类别白名单（种子中文枚举逐字，course.vue CATEGORIES） */
    private static final List<String> CATEGORIES = List.of("通用", "专业", "管理");

    @Override
    public PageResult<HrCourse> page(int pageNum, int pageSize, HrCourseQuery query) {
        int num = HrPages.num(pageNum);
        int size = HrPages.size(pageSize);
        HrCourse condition = new HrCourse();
        if (query != null) {
            condition.setName(query.getName());
            condition.setCategory(query.getCategory());
            condition.setLecturer(query.getLecturer());
        }
        return courseRepository.selectPage(num, size, condition);
    }

    @Override
    public HrCourse detail(Long id) {
        return requireExists(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(HrCourseCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("课程信息不能为空");
        }
        String name = requireName(cmd.getName());
        requireCategory(cmd.getCategory());
        requireNameUnique(name, null);
        validateHoursCredits(cmd.getHours(), cmd.getCredits());
        LocalDateTime now = LocalDateTime.now();
        String operator = HrAudit.userIdStr();
        HrCourse entity = new HrCourse();
        entity.setName(name);
        entity.setCategory(cmd.getCategory());
        entity.setLecturer(cmd.getLecturer() == null ? "" : cmd.getLecturer().trim());
        entity.setHours(cmd.getHours());
        entity.setCredits(cmd.getCredits());
        entity.setDescription(cmd.getDescription() == null ? "" : cmd.getDescription());
        entity.setAttachments(StringUtils.isBlank(cmd.getAttachments()) ? EMPTY_JSON_ARRAY : cmd.getAttachments());
        entity.setRemark(cmd.getRemark());
        entity.setDelFlag(FLAG_OFF);
        entity.setRevision(0);
        entity.setCreateBy(operator);
        entity.setCreateTime(now);
        entity.setUpdateBy(operator);
        entity.setUpdateTime(now);
        // 纯 CRUD 不副作用写 changeLog（B1 裁决红线见类注释）：留痕归调用方成对写/T5 专用端点
        return courseRepository.insert(entity);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(HrCourseCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("课程 id 不能为空");
        }
        HrCourse exist = requireExists(cmd.getId());
        // 先读后改：合并入参与现值后重校字段门（名称唯一排除自身）
        String name = cmd.getName() != null ? requireName(cmd.getName()) : exist.getName();
        String category = cmd.getCategory() != null ? cmd.getCategory() : exist.getCategory();
        BigDecimal hours = cmd.getHours() != null ? cmd.getHours() : exist.getHours();
        BigDecimal credits = cmd.getCredits() != null ? cmd.getCredits() : exist.getCredits();
        requireCategory(category);
        requireNameUnique(name, exist.getId());
        validateHoursCredits(hours, credits);
        exist.setName(name);
        exist.setCategory(category);
        exist.setHours(hours);
        exist.setCredits(credits);
        if (cmd.getLecturer() != null) {
            exist.setLecturer(cmd.getLecturer().trim());
        }
        if (cmd.getDescription() != null) {
            exist.setDescription(cmd.getDescription());
        }
        if (cmd.getAttachments() != null) {
            exist.setAttachments(StringUtils.isBlank(cmd.getAttachments()) ? EMPTY_JSON_ARRAY : cmd.getAttachments());
        }
        if (cmd.getRemark() != null) {
            exist.setRemark(cmd.getRemark());
        }
        // 20261117-chenweihua B4-T4：冻结 DTO 无 revision 字段，null 回退先读值；WHERE revision 乐观锁并发语义保留（冲突仍抛）
        exist.setRevision(cmd.getRevision() != null ? cmd.getRevision() : exist.getRevision());
        exist.setUpdateBy(HrAudit.userIdStr());
        exist.setUpdateTime(LocalDateTime.now());
        if (courseRepository.updateById(exist) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void remove(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要删除的课程");
        }
        // 引用禁删先于删（course.vue removeCourse）：被计划/报名引用即整批拒绝（同一事务零写入）
        List<HrTrainingPlan> plans = allPlans();
        for (Long id : ids) {
            HrCourse exist = requireExists(id);
            int planRefs = 0;
            for (HrTrainingPlan plan : plans) {
                if (planReferences(plan, exist.getId())) {
                    planRefs += 1;
                }
            }
            HrTrainingEnrollment cond = new HrTrainingEnrollment();
            cond.setCourseId(exist.getId());
            long enrollRefs = trainingEnrollmentRepository.selectPage(1, 1, cond).getTotal();
            if (planRefs > 0 || enrollRefs > 0) {
                throw new ServiceException("课程「" + exist.getName() + "」被 " + planRefs + " 个计划、"
                        + enrollRefs + " 条报名引用，禁止删除");
            }
        }
        courseRepository.deleteByIds(ids, HrAudit.userIdStr());
    }

    private HrCourse requireExists(Long id) {
        if (id == null) {
            throw new ServiceException("课程 id 不能为空");
        }
        HrCourse exist = courseRepository.selectById(id);
        if (exist == null) {
            throw new ServiceException(NOT_FOUND);
        }
        return exist;
    }

    private String requireName(String raw) {
        if (StringUtils.isBlank(raw)) {
            throw new ServiceException("课程名称必填");
        }
        return raw.trim();
    }

    private void requireCategory(String category) {
        if (!CATEGORIES.contains(category)) {
            throw new ServiceException("课程类别无效");
        }
    }

    /** 名称唯一门（courseFieldsError：重名排除自身；仓储 name 精确过滤） */
    private void requireNameUnique(String name, Long selfId) {
        HrCourse cond = new HrCourse();
        cond.setName(name);
        for (HrCourse c : courseRepository.selectPage(1, HrPages.MAX_PAGE_SIZE, cond).getRows()) {
            if (!c.getId().equals(selfId)) {
                throw new ServiceException("课程名称已存在：" + name);
            }
        }
    }

    /** 课时/学分门（courseFieldsError：时长>0、学分非负，null 先拦） */
    private void validateHoursCredits(BigDecimal hours, BigDecimal credits) {
        if (hours == null || hours.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ServiceException("时长须为大于 0 的有效数字");
        }
        if (credits == null || credits.compareTo(BigDecimal.ZERO) < 0) {
            throw new ServiceException("学分须为非负有效数字");
        }
    }

    /** 全量计划翻页扫描（引用计数用；仓储永远带 del_flag='0'，演示量级计划数） */
    private List<HrTrainingPlan> allPlans() {
        List<HrTrainingPlan> all = new ArrayList<>();
        int pageNum = 1;
        while (true) {
            PageResult<HrTrainingPlan> page = trainingPlanRepository.selectPage(pageNum, HrPages.MAX_PAGE_SIZE, null);
            all.addAll(page.getRows());
            if (page.getRows().isEmpty() || (long) pageNum * HrPages.MAX_PAGE_SIZE >= page.getTotal()) {
                return all;
            }
            pageNum += 1;
        }
    }

    /** 计划 courseIds JSON 整块是否引用该课程（planRefCountOf 同口径） */
    private boolean planReferences(HrTrainingPlan plan, Long courseId) {
        if (StringUtils.isBlank(plan.getCourseIds()) || !JsonUtils.isJsonArray(plan.getCourseIds())) {
            return false;
        }
        List<String> ids = JsonUtils.parseArray(plan.getCourseIds(), String.class);
        return ids != null && ids.contains(String.valueOf(courseId));
    }
}
