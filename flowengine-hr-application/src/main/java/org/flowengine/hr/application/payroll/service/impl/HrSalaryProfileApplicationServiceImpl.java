package org.flowengine.hr.application.payroll.service.impl;

import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.json.utils.JsonUtils;
import org.flowengine.hr.application.core.support.HrAudit;
import org.flowengine.hr.application.core.support.HrPages;
import org.flowengine.hr.application.payroll.cmd.HrSalaryProfileCmd;
import org.flowengine.hr.application.payroll.query.HrSalaryProfileQuery;
import org.flowengine.hr.application.payroll.service.HrSalaryProfileApplicationService;
import org.flowengine.hr.application.payroll.support.PayrollRules;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.core.projection.HrEmployeeView;
import org.flowengine.hr.domain.core.repository.HrEmployeeProjectionRepository;
import org.flowengine.hr.domain.payroll.entity.HrSalaryItem;
import org.flowengine.hr.domain.payroll.entity.HrSalaryProfile;
import org.flowengine.hr.domain.payroll.entity.HrSalaryProfileVersion;
import org.flowengine.hr.domain.payroll.entity.HrSalaryStructure;
import org.flowengine.hr.domain.payroll.repository.HrSalaryItemRepository;
import org.flowengine.hr.domain.payroll.repository.HrSalaryProfileRepository;
import org.flowengine.hr.domain.payroll.repository.HrSalaryProfileVersionRepository;
import org.flowengine.hr.domain.payroll.repository.HrSalaryStructureRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 定薪档案应用服务实现。
 * 20261117-chenweihua：每人一条（FR-PAY-02 部分唯一索引 uk_hr_salary_profile_user 兜底，服务层前置查重
 * 中文提示——salary-profile.vue resolveDraft「该员工已有定薪档案，请走调薪」同口径）；仅在职可定薪
 * （regular/probation，empStatus 投影派生）。
 *
 * <p>版本链（salary-profile.vue saveProfile 成对写入的后端单事务承接）：create=定薪生首版，
 * update=调薪生新版本（effect_date 链，旧版本不删）；currentVersionId 按 resolveCurrentVersionId（L232-239）
 * 推导——生效日≤今天的版本中取最新（同日取后写入者，仓储 effect_date 倒序+id 倒序首行即最新写入），
 * 全在未来则回落（调薪保持原当前版、定薪落首版）。核算按 effectDate≤月末另行解析（T5 versionOf 口径）。
 * userId/structureId 创建后不可迁移（调薪员工/结构固定，照 B0 防护）。
 *
 * <p>留痕裁决（B1 红线一致）：通用 CRUD 无副作用——不自动写 changeLog，定薪/调薪留痕由前端成对写
 * 或 T5 专用端点原子写（薪资金段掩码照 HrMasks.salary='****'）；展示门控 hr:payroll:salary:view 归 T4。
 * 20261117-chenweihua B4-T4：冻结 DTO 无 revision 字段，编辑 revision 回退先读值；乐观锁并发语义保留（WHERE revision，冲突仍抛）。
 */
@Service("hrSalaryProfileApplicationService")
@RequiredArgsConstructor
public class HrSalaryProfileApplicationServiceImpl implements HrSalaryProfileApplicationService {

    private final HrSalaryProfileRepository salaryProfileRepository;
    private final HrSalaryProfileVersionRepository salaryProfileVersionRepository;
    private final HrSalaryStructureRepository salaryStructureRepository;
    private final HrSalaryItemRepository salaryItemRepository;
    private final HrEmployeeProjectionRepository employeeProjectionRepository;

    private static final String FLAG_OFF = "0";
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND = "定薪档案不存在或已删除";
    private static final String DUPLICATE_MSG = "该员工已有定薪档案，请走调薪";
    private static final String STATUS_REGULAR = "regular";
    private static final String STATUS_PROBATION = "probation";

    @Override
    public PageResult<HrSalaryProfile> page(int pageNum, int pageSize, HrSalaryProfileQuery query) {
        int num = HrPages.num(pageNum);
        int size = HrPages.size(pageSize);
        HrSalaryProfile condition = new HrSalaryProfile();
        if (query != null) {
            condition.setUserId(query.getUserId());
            condition.setStructureId(query.getStructureId());
            condition.setCurrentVersionId(query.getCurrentVersionId());
        }
        return salaryProfileRepository.selectPage(num, size, condition);
    }

    @Override
    public HrSalaryProfile detail(Long id) {
        return requireExists(id);
    }

    @Override
    public HrSalaryProfile detailByUserId(Long userId) {
        if (userId == null) {
            return null;
        }
        return salaryProfileRepository.selectByUserId(userId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(HrSalaryProfileCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("定薪信息不能为空");
        }
        if (cmd.getUserId() == null) {
            throw new ServiceException("请选择员工");
        }
        requireActiveEmployee(cmd.getUserId());
        if (cmd.getStructureId() == null) {
            throw new ServiceException("请选择薪资结构");
        }
        HrSalaryStructure structure = salaryStructureRepository.selectById(cmd.getStructureId());
        if (structure == null) {
            throw new ServiceException("薪资结构不存在");
        }
        // 一人一档：已有档案者拒绝（重复定薪会让版本链失去唯一归属，前端 resolveDraft 同口径）
        if (salaryProfileRepository.selectByUserId(cmd.getUserId()) != null) {
            throw new ServiceException(DUPLICATE_MSG);
        }
        LocalDate effectDate = requireEffectDate(cmd.getEffectDate());
        String sourceDoc = requireSourceDoc(cmd.getSourceDoc());
        List<HrSalaryProfileCmd.ItemAmount> items = validateItems(cmd.getItems(), structure.getId());
        LocalDateTime now = LocalDateTime.now();
        String operator = HrAudit.userIdStr();
        // 档案先落取主键（currentVersionId 暂空），版本引用档案 id，再回填当前版——单事务三步，
        // 失败整体回滚不留孤儿版本（前端成对写入「版本先落档案后写」的后端原子承接）
        HrSalaryProfile profile = new HrSalaryProfile();
        profile.setUserId(cmd.getUserId());
        profile.setStructureId(structure.getId());
        profile.setCurrentVersionId(null);
        profile.setRemark(cmd.getRemark());
        profile.setDelFlag(FLAG_OFF);
        profile.setRevision(0);
        profile.setCreateBy(operator);
        profile.setCreateTime(now);
        profile.setUpdateBy(operator);
        profile.setUpdateTime(now);
        Long profileId = salaryProfileRepository.insert(profile);
        Long versionId = appendVersion(profileId, effectDate, items, sourceDoc, operator, now);
        // 定薪首版即当前版（resolveCurrentVersionId fallback=首版 id；新档案无历史版本，未来生效也落首版）
        profile.setId(profileId);
        profile.setCurrentVersionId(versionId);
        if (salaryProfileRepository.updateById(profile) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
        // 纯 CRUD 不副作用写 changeLog（B1 裁决红线见类注释）：定薪留痕归调用方成对写/T5 专用端点
        return profileId;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(HrSalaryProfileCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("定薪档案 id 不能为空");
        }
        HrSalaryProfile exist = requireExists(cmd.getId());
        // 先读后改：不碰 userId/structureId（调薪员工/结构固定，前端编辑态同口径，照 B0 防护）
        LocalDate effectDate = requireEffectDate(cmd.getEffectDate());
        String sourceDoc = requireSourceDoc(cmd.getSourceDoc());
        List<HrSalaryProfileCmd.ItemAmount> items = validateItems(cmd.getItems(), exist.getStructureId());
        LocalDateTime now = LocalDateTime.now();
        String operator = HrAudit.userIdStr();
        // 调薪生新版本，旧版本不删（历史版本链保留）
        Long versionId = appendVersion(exist.getId(), effectDate, items, sourceDoc, operator, now);
        exist.setCurrentVersionId(resolveCurrentVersionId(exist.getId(), exist.getCurrentVersionId()));
        if (cmd.getRemark() != null) {
            exist.setRemark(cmd.getRemark());
        }
        // 20261117-chenweihua B4-T4：冻结 DTO 无 revision 字段，null 回退先读值；WHERE revision 乐观锁并发语义保留（冲突仍抛）
        exist.setRevision(cmd.getRevision() != null ? cmd.getRevision() : exist.getRevision());
        exist.setUpdateBy(operator);
        exist.setUpdateTime(now);
        if (salaryProfileRepository.updateById(exist) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
        // 纯 CRUD 不副作用写 changeLog（B1 裁决红线见类注释）：调薪留痕归调用方成对写/T5 专用端点
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void remove(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要删除的定薪档案");
        }
        // 仅逻辑删档案；历史版本链保留不删（版本明细是历史留痕依据，照需求说明「旧版本不删」）
        salaryProfileRepository.deleteByIds(ids, HrAudit.userIdStr());
    }

    private HrSalaryProfile requireExists(Long id) {
        if (id == null) {
            throw new ServiceException("定薪档案 id 不能为空");
        }
        HrSalaryProfile exist = salaryProfileRepository.selectById(id);
        if (exist == null) {
            throw new ServiceException(NOT_FOUND);
        }
        return exist;
    }

    /** 仅在职员工可定薪（resolveDraft「仅在职员工可定薪」；empStatus 投影派生 regular/probation） */
    private void requireActiveEmployee(Long userId) {
        HrEmployeeView emp = employeeProjectionRepository.selectEmployeeByUserId(userId);
        if (emp == null || (!STATUS_REGULAR.equals(emp.getEmpStatus()) && !STATUS_PROBATION.equals(emp.getEmpStatus()))) {
            throw new ServiceException("仅在职员工可定薪");
        }
    }

    /** 生效日期必填且为有效日历日（resolveDraft「生效日期须为有效日期」，正则+历法双门） */
    private LocalDate requireEffectDate(String raw) {
        if (StringUtils.isBlank(raw) || !raw.trim().matches("\\d{4}-\\d{2}-\\d{2}")) {
            throw new ServiceException("生效日期须为有效日期");
        }
        try {
            return LocalDate.parse(raw.trim());
        } catch (DateTimeParseException e) {
            throw new ServiceException("生效日期须为有效日期");
        }
    }

    /** 来源单据必填（前端 required 字段，trim 落库） */
    private String requireSourceDoc(String raw) {
        if (StringUtils.isBlank(raw)) {
            throw new ServiceException("来源单据必填");
        }
        return raw.trim();
    }

    /**
     * 金额行校验（resolveDraft：金额非负有效数字，NaN/null 先拦）：itemId 须属该结构
     * （行项目真源 selectByStructureId，防悬空引用让版本链失去项名依据）；逐项 round2 到分。
     */
    private List<HrSalaryProfileCmd.ItemAmount> validateItems(List<HrSalaryProfileCmd.ItemAmount> items, Long structureId) {
        if (items == null || items.isEmpty()) {
            throw new ServiceException("定薪金额行不能为空");
        }
        Map<Long, String> itemNames = new HashMap<>();
        for (HrSalaryItem it : salaryItemRepository.selectByStructureId(structureId)) {
            itemNames.put(it.getId(), it.getName());
        }
        for (HrSalaryProfileCmd.ItemAmount row : items) {
            if (row == null || row.getItemId() == null || !itemNames.containsKey(row.getItemId())) {
                throw new ServiceException("薪资项不属于该薪资结构");
            }
            String name = itemNames.get(row.getItemId());
            if (row.getAmount() == null || row.getAmount().compareTo(BigDecimal.ZERO) < 0) {
                throw new ServiceException("薪资项「" + name + "」金额须为非负有效数字");
            }
            row.setAmount(PayrollRules.round2(row.getAmount()));
        }
        return items;
    }

    /** 版本落库（items 序列化为 JSON 整块文本，itemId ToStringSerializer 字符串防前端精度丢失） */
    private Long appendVersion(Long profileId, LocalDate effectDate, List<HrSalaryProfileCmd.ItemAmount> items,
                               String sourceDoc, String operator, LocalDateTime now) {
        HrSalaryProfileVersion version = new HrSalaryProfileVersion();
        version.setProfileId(profileId);
        version.setEffectDate(effectDate);
        version.setItems(JsonUtils.toJsonString(items));
        version.setSourceDoc(sourceDoc);
        version.setDelFlag(FLAG_OFF);
        version.setRevision(0);
        version.setCreateBy(operator);
        version.setCreateTime(now);
        version.setUpdateBy(operator);
        version.setUpdateTime(now);
        return salaryProfileVersionRepository.insert(version);
    }

    /**
     * currentVersionId 推导（resolveCurrentVersionId L232-239）：生效日≤今天的版本中取最新——
     * 仓储 selectByProfileId 按 effect_date 倒序+id 倒序（同日多版 id 大者=后写入者，前端 reduce>= 同口径），
     * 首行即最新；全在未来回落 fallback（调薪保持原当前版）。
     */
    private Long resolveCurrentVersionId(Long profileId, Long fallback) {
        LocalDate today = LocalDate.now();
        for (HrSalaryProfileVersion v : salaryProfileVersionRepository.selectByProfileId(profileId)) {
            if (v.getEffectDate() != null && !v.getEffectDate().isAfter(today)) {
                return v.getId();
            }
        }
        return fallback;
    }
}
