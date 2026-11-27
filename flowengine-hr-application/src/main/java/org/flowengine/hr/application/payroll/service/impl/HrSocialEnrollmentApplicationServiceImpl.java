package org.flowengine.hr.application.payroll.service.impl;

import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.hr.application.core.support.HrAudit;
import org.flowengine.hr.application.core.support.HrPages;
import org.flowengine.hr.application.payroll.cmd.HrSocialEnrollmentCmd;
import org.flowengine.hr.application.payroll.query.HrSocialEnrollmentQuery;
import org.flowengine.hr.application.payroll.service.HrSocialEnrollmentApplicationService;
import org.flowengine.hr.application.payroll.support.PayrollRules;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.core.projection.HrEmployeeView;
import org.flowengine.hr.domain.core.repository.HrEmployeeProjectionRepository;
import org.flowengine.hr.domain.payroll.entity.HrSocialEnrollment;
import org.flowengine.hr.domain.payroll.entity.HrSocialScheme;
import org.flowengine.hr.domain.payroll.repository.HrSocialEnrollmentRepository;
import org.flowengine.hr.domain.payroll.repository.HrSocialSchemeRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.regex.Pattern;

/**
 * 员工参保登记应用服务实现。
 * 20261117-chenweihua：create 应用层幂等（FR-PAY-06 口径：参保范围无唯一约束，仓储不兜底）——
 * 同员工在缴（endMonth=''）参保查重，social-enrollment.vue resolveEnroll L183「该员工已有在缴参保记录，
 * 请先停缴」逐字口径（用户级在缴唯一蕴含需求说明同 user+scheme 查重，停缴后可重新登记历史保留）。
 * 基数经 PayrollRules.socialBaseClamp 按方案上下限钳制落库（TC-PAY-03 U8/U9）；
 * endMonth 空串=在缴原样存取不转 null（T1 COMMENT）；停缴月不得早于起缴月（saveStop L330）。
 * userId/schemeId/startMonth 创建后不可迁移（换方案走停缴+重新登记）。
 * 20261117-chenweihua 修复轮 R1：update 停缴→在缴恢复同查用户级在缴唯一（排除自身），防双在缴双扣。
 *
 * <p>留痕裁决（B1 红线一致）：通用 CRUD 无副作用——不自动写 changeLog，参保/停缴/基数调整留痕
 * 由前端成对写或 T5 专用端点原子写（基数掩码照 HrMasks.salary）；展示门控 hr:payroll:salary:view 归 T4。
 * 年度基数批量调整前端逐笔 update 编排（saveAdjust），本服务单笔 update 重钳制承接。
 * 20261117-chenweihua B4-T4：冻结 DTO 无 revision 字段，编辑 revision 回退先读值；乐观锁并发语义保留（WHERE revision，冲突仍抛）。
 */
@Service("hrSocialEnrollmentApplicationService")
@RequiredArgsConstructor
public class HrSocialEnrollmentApplicationServiceImpl implements HrSocialEnrollmentApplicationService {

    private final HrSocialEnrollmentRepository socialEnrollmentRepository;
    private final HrSocialSchemeRepository socialSchemeRepository;
    private final HrEmployeeProjectionRepository employeeProjectionRepository;

    private static final String FLAG_OFF = "0";
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND = "参保登记不存在或已删除";
    private static final String DUPLICATE_MSG = "该员工已有在缴参保记录，请先停缴";
    /** 20261117-chenweihua 修复轮 R1（Important-1）：停缴恢复在缴另有在缴即拒，防双在缴→T5 社保双扣 */
    private static final String RESTORE_CONFLICT_MSG = "该员工已有在缴参保记录，不可恢复";
    private static final String STATUS_REGULAR = "regular";
    private static final String STATUS_PROBATION = "probation";
    /** 月份串门（social-enrollment.vue validMonth L58-60：YYYY-MM，月 01-12） */
    private static final Pattern MONTH_RE = Pattern.compile("^\\d{4}-(0[1-9]|1[0-2])$");

    @Override
    public PageResult<HrSocialEnrollment> page(int pageNum, int pageSize, HrSocialEnrollmentQuery query) {
        int num = HrPages.num(pageNum);
        int size = HrPages.size(pageSize);
        HrSocialEnrollment condition = new HrSocialEnrollment();
        if (query != null) {
            condition.setUserId(query.getUserId());
            condition.setSchemeId(query.getSchemeId());
            condition.setStartMonth(query.getStartMonth());
            // endMonth 照 B1 isNotBlank 纪律：空串=在缴不作过滤（「仅在缴」名单经 listActiveByUserId）
            condition.setEndMonth(query.getEndMonth());
        }
        return socialEnrollmentRepository.selectPage(num, size, condition);
    }

    @Override
    public HrSocialEnrollment detail(Long id) {
        return requireExists(id);
    }

    @Override
    public List<HrSocialEnrollment> listActiveByUserId(Long userId) {
        // 在缴过滤（endMonth=''）：仓储 selectByUserId 无 eq '' 专用条件（T2 报告 §7.2），应用层内存过滤承接
        return socialEnrollmentRepository.selectByUserId(userId).stream()
                .filter(e -> "".equals(e.getEndMonth()))
                .toList();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(HrSocialEnrollmentCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("参保登记信息不能为空");
        }
        if (cmd.getUserId() == null) {
            throw new ServiceException("请选择员工");
        }
        requireActiveEmployee(cmd.getUserId());
        if (cmd.getSchemeId() == null) {
            throw new ServiceException("请选择社保方案");
        }
        HrSocialScheme scheme = socialSchemeRepository.selectById(cmd.getSchemeId());
        if (scheme == null) {
            throw new ServiceException("社保方案不存在");
        }
        if (cmd.getBase() == null) {
            throw new ServiceException("基数须为有效数字");
        }
        String startMonth = requireMonth(cmd.getStartMonth());
        // 应用层幂等：同员工在缴查重（用户级，前端 resolveEnroll 同口径；停缴后可重新登记）
        boolean hasActive = socialEnrollmentRepository.selectByUserId(cmd.getUserId()).stream()
                .anyMatch(e -> "".equals(e.getEndMonth()));
        if (hasActive) {
            throw new ServiceException(DUPLICATE_MSG);
        }
        LocalDateTime now = LocalDateTime.now();
        String operator = HrAudit.userIdStr();
        HrSocialEnrollment entity = new HrSocialEnrollment();
        entity.setUserId(cmd.getUserId());
        entity.setSchemeId(scheme.getId());
        // 基数钳制落库（TC-PAY-03）：越界交给 socialBaseClamp，与前端登记写入同口径
        entity.setBase(PayrollRules.round2(PayrollRules.socialBaseClamp(cmd.getBase(), scheme)));
        entity.setStartMonth(startMonth);
        // 新登记恒在缴（resolveEnroll endMonth:''；cmd 携带值不消费，防绕过停缴流程直落停缴态）
        entity.setEndMonth("");
        entity.setRemark(cmd.getRemark());
        entity.setDelFlag(FLAG_OFF);
        entity.setRevision(0);
        entity.setCreateBy(operator);
        entity.setCreateTime(now);
        entity.setUpdateBy(operator);
        entity.setUpdateTime(now);
        // 纯 CRUD 不副作用写 changeLog（B1 裁决红线见类注释）：参保登记留痕归调用方成对写/T5 专用端点
        return socialEnrollmentRepository.insert(entity);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(HrSocialEnrollmentCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("参保登记 id 不能为空");
        }
        HrSocialEnrollment exist = requireExists(cmd.getId());
        // 先读后改：不碰 userId/schemeId/startMonth（归属与起缴期不可迁移，换方案走停缴+重新登记）
        if (cmd.getBase() != null) {
            HrSocialScheme scheme = socialSchemeRepository.selectById(exist.getSchemeId());
            if (scheme == null) {
                throw new ServiceException("社保方案不存在");
            }
            // 基数调整重钳制（saveAdjust 口径：登记后方案可能调整，写入与展示同用 socialBaseClamp）
            exist.setBase(PayrollRules.round2(PayrollRules.socialBaseClamp(cmd.getBase(), scheme)));
        }
        if (cmd.getEndMonth() != null) {
            if (cmd.getEndMonth().isBlank()) {
                // 20261117-chenweihua 修复轮 R1（Important-1）：已停缴记录清空停缴月=恢复在缴，
                // 复用 create 的用户级在缴查重（listActiveByUserId 排除自身 id）——另有在缴即拒，
                // 否则双在缴击穿唯一口径→T5 社保双扣；本就在缴（''）幂等落库不查重
                if (StringUtils.isNotBlank(exist.getEndMonth())
                        && listActiveByUserId(exist.getUserId()).stream()
                                .anyMatch(e -> !exist.getId().equals(e.getId()))) {
                    throw new ServiceException(RESTORE_CONFLICT_MSG);
                }
                // 空串=在缴（清空停缴月恢复在缴，原样存取不转 null）
                exist.setEndMonth("");
            } else {
                String endMonth = requireMonth(cmd.getEndMonth());
                if (endMonth.compareTo(exist.getStartMonth()) < 0) {
                    throw new ServiceException("停缴月不得早于起缴月");
                }
                exist.setEndMonth(endMonth);
            }
        }
        if (cmd.getRemark() != null) {
            exist.setRemark(cmd.getRemark());
        }
        // 20261117-chenweihua B4-T4：冻结 DTO 无 revision 字段，null 回退先读值；WHERE revision 乐观锁并发语义保留（冲突仍抛）
        exist.setRevision(cmd.getRevision() != null ? cmd.getRevision() : exist.getRevision());
        exist.setUpdateBy(HrAudit.userIdStr());
        exist.setUpdateTime(LocalDateTime.now());
        if (socialEnrollmentRepository.updateById(exist) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
        // 纯 CRUD 不副作用写 changeLog（B1 裁决红线见类注释）：停缴/基数调整留痕归调用方成对写/T5 专用端点
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void remove(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要删除的参保登记");
        }
        socialEnrollmentRepository.deleteByIds(ids, HrAudit.userIdStr());
    }

    private HrSocialEnrollment requireExists(Long id) {
        if (id == null) {
            throw new ServiceException("参保登记 id 不能为空");
        }
        HrSocialEnrollment exist = socialEnrollmentRepository.selectById(id);
        if (exist == null) {
            throw new ServiceException(NOT_FOUND);
        }
        return exist;
    }

    /** 仅在职员工可参保（resolveEnroll「仅在职员工可参保」；empStatus 投影派生 regular/probation） */
    private void requireActiveEmployee(Long userId) {
        HrEmployeeView emp = employeeProjectionRepository.selectEmployeeByUserId(userId);
        if (emp == null || (!STATUS_REGULAR.equals(emp.getEmpStatus()) && !STATUS_PROBATION.equals(emp.getEmpStatus()))) {
            throw new ServiceException("仅在职员工可参保");
        }
    }

    /** 月份有效年月门（「月份须为有效年月（YYYY-MM）」逐字文案） */
    private String requireMonth(String raw) {
        String v = raw == null ? "" : raw.trim();
        if (!MONTH_RE.matcher(v).matches()) {
            throw new ServiceException("月份须为有效年月（YYYY-MM）");
        }
        return v;
    }
}
