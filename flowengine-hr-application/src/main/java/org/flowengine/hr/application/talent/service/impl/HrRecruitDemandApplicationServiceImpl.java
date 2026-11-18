package org.flowengine.hr.application.talent.service.impl;

import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.hr.application.core.support.HrAudit;
import org.flowengine.hr.application.core.support.HrPages;
import org.flowengine.hr.application.talent.cmd.HrRecruitDemandCmd;
import org.flowengine.hr.application.talent.query.HrRecruitDemandQuery;
import org.flowengine.hr.application.talent.service.HrRecruitDemandApplicationService;
import org.flowengine.hr.application.talent.vo.HrRecruitDemandVo;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.talent.entity.HrRecruitDemand;
import org.flowengine.hr.domain.talent.repository.HrJobPostingRepository;
import org.flowengine.hr.domain.talent.repository.HrRecruitDemandRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.List;

/**
 * 招聘需求应用服务实现。
 * 20261117-chenweihua：字段门照 demand.vue demandFieldsError（人数正整数/到岗日正则+历法双门）；
 * create 置 draft，审批预留 processInstanceId 恒空直到对接 Flowable（demand.vue 先例）；
 * 通用 update/remove 仅 draft 可改/可删（resolveDemand「仅草稿状态可编辑」+ removeDemand 同口径），
 * remove 另受职位引用禁删守卫（「需求被 N 个职位引用，禁止删除」——删掉会让职位失去关联需求依据）。
 *
 * <p>超编判定（headcountCheck 消费 hr_headcount 编制比对 + overReason 必填门）归 T5 送审动作：
 * B0 应用层无 headcountCheck 等价纯函数，且编制余量随在职人数漂移属送审时点裁决；
 * 本层 overReason 空串原样存取不转 null（schema COMMENT 口径）。
 * deptId/postId 存在性不跨模块查 sys_dept/sys_post（照 B0 先例，前端 map 存在性门由 T4 选项接口承接）。
 *
 * <p>留痕裁决（B1/B2 红线一致）：通用 CRUD 无副作用——不自动写 changeLog，联动归 T5 专用端点。
 * 20261117-chenweihua B4-T4：冻结 DTO 无 revision 字段，编辑 revision 回退先读值；乐观锁并发语义保留（WHERE revision，冲突仍抛）。
 */
@Service("hrRecruitDemandApplicationService")
@RequiredArgsConstructor
public class HrRecruitDemandApplicationServiceImpl implements HrRecruitDemandApplicationService {

    private final HrRecruitDemandRepository recruitDemandRepository;
    private final HrJobPostingRepository jobPostingRepository;

    private static final String FLAG_OFF = "0";
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND = "招聘需求不存在或已删除";
    private static final String STATUS_DRAFT = "draft";

    @Override
    public PageResult<HrRecruitDemandVo> page(int pageNum, int pageSize, HrRecruitDemandQuery query) {
        int num = HrPages.num(pageNum);
        int size = HrPages.size(pageSize);
        HrRecruitDemand condition = new HrRecruitDemand();
        if (query != null) {
            condition.setDeptId(query.getDeptId());
            condition.setPostId(query.getPostId());
            condition.setStatus(query.getStatus());
        }
        // Minor-4（照 B2 HrPayrollRunApplicationServiceImpl）：公共列 @JsonIgnore，出参经 VO 显式回填
        PageResult<HrRecruitDemand> page = recruitDemandRepository.selectPage(num, size, condition);
        return PageResult.of(page.getRows().stream().map(HrRecruitDemandVo::from).toList(),
                page.getTotal(), page.getPageNum(), page.getPageSize());
    }

    @Override
    public HrRecruitDemandVo detail(Long id) {
        return HrRecruitDemandVo.from(requireExists(id));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(HrRecruitDemandCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("招聘需求信息不能为空");
        }
        LocalDate deadline = validateFields(cmd.getDeptId(), cmd.getPostId(), cmd.getHeadcount(), cmd.getDeadline());
        LocalDateTime now = LocalDateTime.now();
        String operator = HrAudit.userIdStr();
        HrRecruitDemand entity = new HrRecruitDemand();
        entity.setDeptId(cmd.getDeptId());
        entity.setPostId(cmd.getPostId());
        entity.setHeadcount(cmd.getHeadcount());
        entity.setDeadline(deadline);
        entity.setReason(cmd.getReason() == null ? "" : cmd.getReason().trim());
        entity.setOverReason(cmd.getOverReason() == null ? "" : cmd.getOverReason().trim());
        entity.setStatus(STATUS_DRAFT);
        // 审批预留：对接 Flowable 前恒空（DTO 空串↔null 应用层互映射，schema COMMENT 口径）
        entity.setProcessInstanceId(null);
        entity.setRemark(cmd.getRemark());
        entity.setDelFlag(FLAG_OFF);
        entity.setRevision(0);
        entity.setCreateBy(operator);
        entity.setCreateTime(now);
        entity.setUpdateBy(operator);
        entity.setUpdateTime(now);
        // 纯 CRUD 不副作用写 changeLog（B1 裁决红线见类注释）：留痕归调用方成对写/T5 专用端点
        return recruitDemandRepository.insert(entity);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(HrRecruitDemandCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("招聘需求 id 不能为空");
        }
        HrRecruitDemand exist = requireExists(cmd.getId());
        // 状态门（demand.vue resolveDemand）：仅草稿可编辑，送审后冻结防改坏审批依据
        if (!STATUS_DRAFT.equals(exist.getStatus())) {
            throw new ServiceException("仅草稿状态可编辑");
        }
        // 先读后改：合并入参与现值后重校字段门；不碰 status/processInstanceId/createBy/createTime
        Long deptId = cmd.getDeptId() != null ? cmd.getDeptId() : exist.getDeptId();
        Long postId = cmd.getPostId() != null ? cmd.getPostId() : exist.getPostId();
        Integer headcount = cmd.getHeadcount() != null ? cmd.getHeadcount() : exist.getHeadcount();
        String deadlineRaw = cmd.getDeadline() != null ? cmd.getDeadline()
                : (exist.getDeadline() == null ? null : exist.getDeadline().toString());
        LocalDate deadline = validateFields(deptId, postId, headcount, deadlineRaw);
        exist.setDeptId(deptId);
        exist.setPostId(postId);
        exist.setHeadcount(headcount);
        exist.setDeadline(deadline);
        if (cmd.getReason() != null) {
            exist.setReason(cmd.getReason().trim());
        }
        if (cmd.getOverReason() != null) {
            exist.setOverReason(cmd.getOverReason().trim());
        }
        if (cmd.getRemark() != null) {
            exist.setRemark(cmd.getRemark());
        }
        // 20261117-chenweihua B4-T4：冻结 DTO 无 revision 字段，null 回退先读值；WHERE revision 乐观锁并发语义保留（冲突仍抛）
        exist.setRevision(cmd.getRevision() != null ? cmd.getRevision() : exist.getRevision());
        exist.setUpdateBy(HrAudit.userIdStr());
        exist.setUpdateTime(LocalDateTime.now());
        if (recruitDemandRepository.updateById(exist) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void remove(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要删除的招聘需求");
        }
        // 状态门+引用禁删先于删（demand.vue removeDemand）：任一越权即整批拒绝（同一事务零写入）
        for (Long id : ids) {
            HrRecruitDemand exist = requireExists(id);
            if (!STATUS_DRAFT.equals(exist.getStatus())) {
                throw new ServiceException("仅草稿状态可删除");
            }
            int refs = jobPostingRepository.selectByDemandId(exist.getId()).size();
            if (refs > 0) {
                throw new ServiceException("需求被 " + refs + " 个职位引用，禁止删除");
            }
        }
        recruitDemandRepository.deleteByIds(ids, HrAudit.userIdStr());
    }

    private HrRecruitDemand requireExists(Long id) {
        if (id == null) {
            throw new ServiceException("招聘需求 id 不能为空");
        }
        HrRecruitDemand exist = recruitDemandRepository.selectById(id);
        if (exist == null) {
            throw new ServiceException(NOT_FOUND);
        }
        return exist;
    }

    /** 字段门（demand.vue demandFieldsError L163-169 逐门口径）；部门/岗位存在性不跨模块查（照 B0） */
    private LocalDate validateFields(Long deptId, Long postId, Integer headcount, String deadlineRaw) {
        if (deptId == null) {
            throw new ServiceException("请选择用人部门");
        }
        if (postId == null) {
            throw new ServiceException("请选择招聘岗位");
        }
        if (headcount == null || headcount < 1) {
            throw new ServiceException("人数须为正整数");
        }
        if (StringUtils.isBlank(deadlineRaw) || !deadlineRaw.trim().matches("\\d{4}-\\d{2}-\\d{2}")) {
            throw new ServiceException("期望到岗日须为有效日期");
        }
        try {
            return LocalDate.parse(deadlineRaw.trim());
        } catch (DateTimeParseException e) {
            throw new ServiceException("期望到岗日须为有效日期");
        }
    }
}
