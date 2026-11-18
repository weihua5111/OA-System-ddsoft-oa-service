package org.flowengine.hr.application.payroll.service.impl;

import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.json.utils.JsonUtils;
import org.flowengine.hr.application.core.support.HrAudit;
import org.flowengine.hr.application.core.support.HrPages;
import org.flowengine.hr.application.payroll.cmd.HrSalaryStructureCmd;
import org.flowengine.hr.application.payroll.query.HrSalaryStructureQuery;
import org.flowengine.hr.application.payroll.service.HrSalaryStructureApplicationService;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.payroll.entity.HrSalaryProfile;
import org.flowengine.hr.domain.payroll.entity.HrSalaryStructure;
import org.flowengine.hr.domain.payroll.repository.HrSalaryProfileRepository;
import org.flowengine.hr.domain.payroll.repository.HrSalaryStructureRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 薪资结构应用服务实现。
 * 20261117-chenweihua：照 B0 通用 CRUD 四件套（先读后改/审计/事务/revision 冲突文案）。
 * itemIds 为薪资项 id 数组 JSON 整块文本（契约投影，行项目真源 hr_salary_item.structure_id，T2 口径），
 * 缺省 '[]'，非空须为合法 JSON 数组。
 *
 * <p>留痕裁决（B1 红线一致）：通用 CRUD 无副作用——不自动写 changeLog，结构留痕由前端后台态成对写
 * （salary-structure.vue applyLocalStructure/logChange）或 T5 专用端点原子写。
 * 20261117-chenweihua B2-T5：被定薪档案引用的结构禁删守卫下沉服务层（T4 Minor-2，
 * salary-structure.vue removeStructure L285-289 同口径——删掉会让档案失去薪资项与核算依据）。
 * 20261117-chenweihua B4-T4：冻结 DTO 无 revision 字段，编辑 revision 回退先读值；乐观锁并发语义保留（WHERE revision，冲突仍抛）。
 */
@Service("hrSalaryStructureApplicationService")
@RequiredArgsConstructor
public class HrSalaryStructureApplicationServiceImpl implements HrSalaryStructureApplicationService {

    private final HrSalaryStructureRepository salaryStructureRepository;
    private final HrSalaryProfileRepository salaryProfileRepository;

    private static final String FLAG_OFF = "0";
    private static final String EMPTY_JSON_ARRAY = "[]";
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND = "薪资结构不存在或已删除";

    @Override
    public PageResult<HrSalaryStructure> page(int pageNum, int pageSize, HrSalaryStructureQuery query) {
        int num = HrPages.num(pageNum);
        int size = HrPages.size(pageSize);
        HrSalaryStructure condition = new HrSalaryStructure();
        if (query != null) {
            condition.setName(query.getName());
            condition.setScope(query.getScope());
        }
        return salaryStructureRepository.selectPage(num, size, condition);
    }

    @Override
    public HrSalaryStructure detail(Long id) {
        return requireExists(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(HrSalaryStructureCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("薪资结构信息不能为空");
        }
        if (StringUtils.isBlank(cmd.getName())) {
            throw new ServiceException("请填写结构名称");
        }
        if (StringUtils.isBlank(cmd.getScope())) {
            throw new ServiceException("请填写适用范围");
        }
        String itemIds = normalizeItemIds(cmd.getItemIds());
        LocalDateTime now = LocalDateTime.now();
        String operator = HrAudit.userIdStr();
        HrSalaryStructure entity = new HrSalaryStructure();
        entity.setName(cmd.getName().trim());
        entity.setScope(cmd.getScope().trim());
        entity.setItemIds(itemIds);
        entity.setRemark(cmd.getRemark());
        entity.setDelFlag(FLAG_OFF);
        entity.setRevision(0);
        entity.setCreateBy(operator);
        entity.setCreateTime(now);
        entity.setUpdateBy(operator);
        entity.setUpdateTime(now);
        // 纯 CRUD 不副作用写 changeLog（B1 裁决红线见类注释）
        return salaryStructureRepository.insert(entity);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(HrSalaryStructureCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("薪资结构 id 不能为空");
        }
        HrSalaryStructure exist = requireExists(cmd.getId());
        // 先读后改：仓储 updateById 整行 SET（null 覆盖），只覆盖 Cmd 携带的可改字段
        if (cmd.getName() != null) {
            if (StringUtils.isBlank(cmd.getName())) {
                throw new ServiceException("请填写结构名称");
            }
            exist.setName(cmd.getName().trim());
        }
        if (cmd.getScope() != null) {
            if (StringUtils.isBlank(cmd.getScope())) {
                throw new ServiceException("请填写适用范围");
            }
            exist.setScope(cmd.getScope().trim());
        }
        if (cmd.getItemIds() != null) {
            exist.setItemIds(normalizeItemIds(cmd.getItemIds()));
        }
        if (cmd.getRemark() != null) {
            exist.setRemark(cmd.getRemark());
        }
        // 20261117-chenweihua B4-T4：冻结 DTO 无 revision 字段，null 回退先读值；WHERE revision 乐观锁并发语义保留（冲突仍抛）
        exist.setRevision(cmd.getRevision() != null ? cmd.getRevision() : exist.getRevision());
        exist.setUpdateBy(HrAudit.userIdStr());
        exist.setUpdateTime(LocalDateTime.now());
        if (salaryStructureRepository.updateById(exist) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void remove(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要删除的薪资结构");
        }
        // 引用禁删先于删除（前端 removeStructure 口径）：被定薪档案引用的结构删掉会让档案失去核算依据
        for (Long id : ids) {
            HrSalaryProfile condition = new HrSalaryProfile();
            condition.setStructureId(id);
            long refs = salaryProfileRepository.selectPage(1, 1, condition).getTotal();
            if (refs > 0) {
                HrSalaryStructure structure = salaryStructureRepository.selectById(id);
                String name = structure == null ? String.valueOf(id) : structure.getName();
                throw new ServiceException("薪资结构「" + name + "」被定薪档案引用（" + refs + " 人），禁止删除");
            }
        }
        salaryStructureRepository.deleteByIds(ids, HrAudit.userIdStr());
    }

    private HrSalaryStructure requireExists(Long id) {
        if (id == null) {
            throw new ServiceException("薪资结构 id 不能为空");
        }
        HrSalaryStructure exist = salaryStructureRepository.selectById(id);
        if (exist == null) {
            throw new ServiceException(NOT_FOUND);
        }
        return exist;
    }

    /** itemIds 缺省 '[]'（DB DEFAULT）；非空须为合法 JSON 数组（整块文本契约，防脏串落库） */
    private String normalizeItemIds(String raw) {
        if (StringUtils.isBlank(raw)) {
            return EMPTY_JSON_ARRAY;
        }
        if (!JsonUtils.isJsonArray(raw)) {
            throw new ServiceException("薪资项清单须为 JSON 数组文本");
        }
        return raw;
    }
}
