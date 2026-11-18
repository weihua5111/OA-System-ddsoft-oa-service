package org.flowengine.hr.application.payroll.service.impl;

import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.hr.application.core.support.HrAudit;
import org.flowengine.hr.application.core.support.HrPages;
import org.flowengine.hr.application.payroll.cmd.HrSocialSchemeCmd;
import org.flowengine.hr.application.payroll.query.HrSocialSchemeQuery;
import org.flowengine.hr.application.payroll.service.HrSocialSchemeApplicationService;
import org.flowengine.hr.application.payroll.support.PayrollRules;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.payroll.entity.HrSocialEnrollment;
import org.flowengine.hr.domain.payroll.entity.HrSocialScheme;
import org.flowengine.hr.domain.payroll.repository.HrSocialEnrollmentRepository;
import org.flowengine.hr.domain.payroll.repository.HrSocialSchemeRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;
import java.util.function.Function;

/**
 * 社保公积金方案应用服务实现。
 * 20261117-chenweihua：照 B0 通用 CRUD 四件套；模型校验照 social-scheme.vue schemeError（L165-178）——
 * 年度 1970~2100、10 项比率 0-1 有效数字（NaN/null 先拦）、基数非负且下限≤上限；
 * 同城市同年度唯一（saveScheme「该城市该年度已有社保方案」，编辑排除自身）。
 * 比率落库 setScale(4, HALF_UP)（DB numeric(8,4)），基数 round2 到分（numeric(12,2)）。
 *
 * <p>留痕裁决（B1 红线一致）：通用 CRUD 无副作用——不自动写 changeLog（比例/上下限为城市政策参数
 * 非个人薪资，留痕不涉掩码口径）。20261117-chenweihua B2-T5：被参保登记引用的方案禁删守卫下沉服务层
 * （T4 Minor-2，social-scheme.vue removeScheme L264-267 同口径——删掉会让参保失去比例与上下限依据）。
 * 20261117-chenweihua B4-T4：冻结 DTO 无 revision 字段，编辑 revision 回退先读值；乐观锁并发语义保留（WHERE revision，冲突仍抛）。
 */
@Service("hrSocialSchemeApplicationService")
@RequiredArgsConstructor
public class HrSocialSchemeApplicationServiceImpl implements HrSocialSchemeApplicationService {

    private final HrSocialSchemeRepository socialSchemeRepository;
    private final HrSocialEnrollmentRepository socialEnrollmentRepository;

    private static final String FLAG_OFF = "0";
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND = "社保方案不存在或已删除";

    /**
     * 比率字段拍平映射表（social-scheme.vue RATE_FIELDS L62-73 逐字：实体取值器 ↔ 校验点名标签，
     * 两处同一真源；injury/maternity 仅 unit 个人不缴）。
     */
    private static final List<RateField> RATE_FIELDS = List.of(
            new RateField(HrSocialScheme::getPensionUnit, "养老单位"),
            new RateField(HrSocialScheme::getPensionPersonal, "养老个人"),
            new RateField(HrSocialScheme::getMedicalUnit, "医疗单位"),
            new RateField(HrSocialScheme::getMedicalPersonal, "医疗个人"),
            new RateField(HrSocialScheme::getUnemploymentUnit, "失业单位"),
            new RateField(HrSocialScheme::getUnemploymentPersonal, "失业个人"),
            new RateField(HrSocialScheme::getInjuryUnit, "工伤单位"),
            new RateField(HrSocialScheme::getMaternityUnit, "生育单位"),
            new RateField(HrSocialScheme::getHousingFundUnit, "公积金单位"),
            new RateField(HrSocialScheme::getHousingFundPersonal, "公积金个人")
    );

    /** 比率取值器 + 点名标签（前端 RATE_FIELDS 的 Java 投影） */
    private record RateField(Function<HrSocialScheme, BigDecimal> getter, String label) {
    }

    @Override
    public PageResult<HrSocialScheme> page(int pageNum, int pageSize, HrSocialSchemeQuery query) {
        int num = HrPages.num(pageNum);
        int size = HrPages.size(pageSize);
        HrSocialScheme condition = new HrSocialScheme();
        if (query != null) {
            condition.setCity(query.getCity());
            condition.setYear(query.getYear());
        }
        return socialSchemeRepository.selectPage(num, size, condition);
    }

    @Override
    public HrSocialScheme detail(Long id) {
        return requireExists(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(HrSocialSchemeCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("社保方案信息不能为空");
        }
        if (StringUtils.isBlank(cmd.getCity())) {
            throw new ServiceException("请填写参保城市");
        }
        HrSocialScheme entity = new HrSocialScheme();
        entity.setCity(cmd.getCity().trim());
        applyAndValidate(entity, cmd);
        requireCityYearUnique(entity.getCity(), entity.getYear(), null);
        LocalDateTime now = LocalDateTime.now();
        String operator = HrAudit.userIdStr();
        entity.setRemark(cmd.getRemark());
        entity.setDelFlag(FLAG_OFF);
        entity.setRevision(0);
        entity.setCreateBy(operator);
        entity.setCreateTime(now);
        entity.setUpdateBy(operator);
        entity.setUpdateTime(now);
        // 纯 CRUD 不副作用写 changeLog（B1 裁决红线见类注释）
        return socialSchemeRepository.insert(entity);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(HrSocialSchemeCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("社保方案 id 不能为空");
        }
        HrSocialScheme exist = requireExists(cmd.getId());
        // 先读后改：只覆盖 Cmd 携带的可改字段（city/year 可改，前端编辑态同口径，唯一查重排除自身）
        if (cmd.getCity() != null) {
            if (StringUtils.isBlank(cmd.getCity())) {
                throw new ServiceException("请填写参保城市");
            }
            exist.setCity(cmd.getCity().trim());
        }
        applyAndValidate(exist, cmd);
        requireCityYearUnique(exist.getCity(), exist.getYear(), exist.getId());
        if (cmd.getRemark() != null) {
            exist.setRemark(cmd.getRemark());
        }
        // 20261117-chenweihua B4-T4：冻结 DTO 无 revision 字段，null 回退先读值；WHERE revision 乐观锁并发语义保留（冲突仍抛）
        exist.setRevision(cmd.getRevision() != null ? cmd.getRevision() : exist.getRevision());
        exist.setUpdateBy(HrAudit.userIdStr());
        exist.setUpdateTime(LocalDateTime.now());
        if (socialSchemeRepository.updateById(exist) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void remove(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要删除的社保方案");
        }
        // 引用禁删先于删除（前端 removeScheme 口径）：被参保登记引用的方案删掉会让参保失去比例与上下限依据
        for (Long id : ids) {
            HrSocialEnrollment condition = new HrSocialEnrollment();
            condition.setSchemeId(id);
            long refs = socialEnrollmentRepository.selectPage(1, 1, condition).getTotal();
            if (refs > 0) {
                HrSocialScheme scheme = socialSchemeRepository.selectById(id);
                String name = scheme == null ? String.valueOf(id) : scheme.getCity() + " " + scheme.getYear();
                throw new ServiceException("社保方案「" + name + "」被参保登记引用（" + refs + " 人），禁止删除");
            }
        }
        socialSchemeRepository.deleteByIds(ids, HrAudit.userIdStr());
    }

    private HrSocialScheme requireExists(Long id) {
        if (id == null) {
            throw new ServiceException("社保方案 id 不能为空");
        }
        HrSocialScheme exist = socialSchemeRepository.selectById(id);
        if (exist == null) {
            throw new ServiceException(NOT_FOUND);
        }
        return exist;
    }

    /**
     * 年度/比率/基数校验并落值（schemeError 逐字口径；cmd 字段 null 时保留实体原值——
     * create 态实体空，null 比率/基数按缺数拒绝，update 态 null=不改）。
     */
    private void applyAndValidate(HrSocialScheme entity, HrSocialSchemeCmd cmd) {
        if (cmd.getYear() != null) {
            entity.setYear(cmd.getYear());
        }
        if (entity.getYear() == null || entity.getYear() < 1970 || entity.getYear() > 2100) {
            throw new ServiceException("年度须为有效年份");
        }
        applyRate(entity, unitOf(cmd.getPension(), cmd.getPensionUnit()), HrSocialScheme::setPensionUnit, "养老单位");
        applyRate(entity, personalOf(cmd.getPension(), cmd.getPensionPersonal()), HrSocialScheme::setPensionPersonal, "养老个人");
        applyRate(entity, unitOf(cmd.getMedical(), cmd.getMedicalUnit()), HrSocialScheme::setMedicalUnit, "医疗单位");
        applyRate(entity, personalOf(cmd.getMedical(), cmd.getMedicalPersonal()), HrSocialScheme::setMedicalPersonal, "医疗个人");
        applyRate(entity, unitOf(cmd.getUnemployment(), cmd.getUnemploymentUnit()), HrSocialScheme::setUnemploymentUnit, "失业单位");
        applyRate(entity, personalOf(cmd.getUnemployment(), cmd.getUnemploymentPersonal()), HrSocialScheme::setUnemploymentPersonal, "失业个人");
        applyRate(entity, unitOf(cmd.getInjury(), cmd.getInjuryUnit()), HrSocialScheme::setInjuryUnit, "工伤单位");
        applyRate(entity, unitOf(cmd.getMaternity(), cmd.getMaternityUnit()), HrSocialScheme::setMaternityUnit, "生育单位");
        applyRate(entity, unitOf(cmd.getHousingFund(), cmd.getHousingFundUnit()), HrSocialScheme::setHousingFundUnit, "公积金单位");
        applyRate(entity, personalOf(cmd.getHousingFund(), cmd.getHousingFundPersonal()), HrSocialScheme::setHousingFundPersonal, "公积金个人");
        for (RateField f : RATE_FIELDS) {
            BigDecimal v = f.getter().apply(entity);
            if (v == null || v.compareTo(BigDecimal.ZERO) < 0 || v.compareTo(BigDecimal.ONE) > 0) {
                throw new ServiceException("比例「" + f.label() + "」须为 0-1 之间的有效数字");
            }
        }
        if (cmd.getBaseMin() != null) {
            entity.setBaseMin(cmd.getBaseMin());
        }
        if (cmd.getBaseMax() != null) {
            entity.setBaseMax(cmd.getBaseMax());
        }
        BigDecimal min = entity.getBaseMin();
        BigDecimal max = entity.getBaseMax();
        if (min == null || min.compareTo(BigDecimal.ZERO) < 0 || max == null || max.compareTo(BigDecimal.ZERO) < 0) {
            throw new ServiceException("基数须为非负有效数字");
        }
        if (min.compareTo(max) > 0) {
            throw new ServiceException("基数下限不得高于上限");
        }
        entity.setBaseMin(PayrollRules.round2(min));
        entity.setBaseMax(PayrollRules.round2(max));
    }

    /**
     * 单项比率落值：null=不改（create 态留 null 由区间门拒）；非空 setScale(4, HALF_UP)（DB numeric(8,4)）
     */
    private void applyRate(HrSocialScheme entity, BigDecimal value,
                           java.util.function.BiConsumer<HrSocialScheme, BigDecimal> setter, String label) {
        if (value == null) {
            return;
        }
        if (value.compareTo(BigDecimal.ZERO) < 0 || value.compareTo(BigDecimal.ONE) > 0) {
            throw new ServiceException("比例「" + label + "」须为 0-1 之间的有效数字");
        }
        setter.accept(entity, value.setScale(4, RoundingMode.HALF_UP));
    }

    /**
     * 20261117-chenweihua B4-T4：入参双形状分解——嵌套分量优先（DTO 形状，toScheme 实际提交），
     * 嵌套对象或分量为 null 时回落拍平键（表单模型键直发兼容）；两者皆 null=null 不改，
     * 先读后改口径不变（分解只取值，落值/校验仍走 applyRate 同一门）。
     */
    private static BigDecimal unitOf(HrSocialSchemeCmd.RatePair pair, BigDecimal flat) {
        return pair != null && pair.getUnit() != null ? pair.getUnit() : flat;
    }

    private static BigDecimal personalOf(HrSocialSchemeCmd.RatePair pair, BigDecimal flat) {
        return pair != null && pair.getPersonal() != null ? pair.getPersonal() : flat;
    }

    private static BigDecimal unitOf(HrSocialSchemeCmd.UnitOnly unitOnly, BigDecimal flat) {
        return unitOnly != null && unitOnly.getUnit() != null ? unitOnly.getUnit() : flat;
    }

    /**
     * 同城市同年度唯一（编辑排除自身）。仓储 selectPage city 为模糊匹配，此处按 year 取页后内存精确比对
     * city.equals（防「北京」误匹配「北京市」类模糊命中）；单年度方案数=城市数，500 页长上限内取尽
     * （HrPages.MAX_PAGE_SIZE 口径，超出属异常数据规模，疑虑见报告）。
     */
    private void requireCityYearUnique(String city, Integer year, Long excludeId) {
        HrSocialScheme condition = new HrSocialScheme();
        condition.setYear(year);
        PageResult<HrSocialScheme> sameYear = socialSchemeRepository.selectPage(1, HrPages.MAX_PAGE_SIZE, condition);
        boolean dup = sameYear.getRows().stream()
                .anyMatch(s -> city.equals(s.getCity()) && !s.getId().equals(excludeId));
        if (dup) {
            throw new ServiceException("该城市该年度已有社保方案");
        }
    }
}
