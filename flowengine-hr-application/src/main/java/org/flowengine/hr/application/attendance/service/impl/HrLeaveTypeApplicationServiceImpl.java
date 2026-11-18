package org.flowengine.hr.application.attendance.service.impl;

import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.hr.application.attendance.cmd.HrLeaveTypeCmd;
import org.flowengine.hr.application.attendance.query.HrLeaveTypeQuery;
import org.flowengine.hr.application.attendance.service.HrLeaveTypeApplicationService;
import org.flowengine.hr.application.core.support.HrAudit;
import org.flowengine.hr.application.core.support.HrPages;
import org.flowengine.hr.domain.attendance.entity.HrLeaveType;
import org.flowengine.hr.domain.attendance.repository.HrLeaveTypeRepository;
import org.flowengine.hr.domain.common.PageResult;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 假期类型应用服务实现。
 * 20261117-chenweihua：minUnit 白名单 halfDay/hour（前端 attendance.ts minUnit union）；
 * payRatio 计薪比例 0~1（schema numeric(5,2) COMMENT 口径，病假 0.6 为演示制度值）；
 * 缺省值照 schema DEFAULT（paid true/payRatio 1/minUnit halfDay/needAttachment false/annualQuota false）；
 * 先读后改/审计/乐观锁照 B0。
 * 20261117-chenweihua B4-T4：冻结 DTO 无 revision 字段，编辑 revision 回退先读值；乐观锁并发语义保留（WHERE revision，冲突仍抛）。
 */
@Service("hrLeaveTypeApplicationService")
@RequiredArgsConstructor
public class HrLeaveTypeApplicationServiceImpl implements HrLeaveTypeApplicationService {

    private final HrLeaveTypeRepository leaveTypeRepository;

    private static final String FLAG_OFF = "0";
    private static final String MIN_UNIT_HALF_DAY = "halfDay";
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND = "假期类型不存在或已删除";
    /** 20261117-chenweihua：最小请假单位二值白名单（与前端 attendance.ts minUnit union 同口径） */
    private static final List<String> MIN_UNITS = List.of("halfDay", "hour");

    @Override
    public PageResult<HrLeaveType> page(int pageNum, int pageSize, HrLeaveTypeQuery query) {
        int num = HrPages.num(pageNum);
        int size = HrPages.size(pageSize);
        HrLeaveType condition = new HrLeaveType();
        if (query != null) {
            condition.setName(query.getName());
            condition.setPaid(query.getPaid());
            condition.setMinUnit(query.getMinUnit());
            condition.setNeedAttachment(query.getNeedAttachment());
            condition.setAnnualQuota(query.getAnnualQuota());
        }
        return leaveTypeRepository.selectPage(num, size, condition);
    }

    @Override
    public HrLeaveType detail(Long id) {
        return requireExists(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(HrLeaveTypeCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("假期类型信息不能为空");
        }
        if (StringUtils.isBlank(cmd.getName())) {
            throw new ServiceException("请填写假期名称");
        }
        String minUnit = StringUtils.isBlank(cmd.getMinUnit()) ? MIN_UNIT_HALF_DAY : cmd.getMinUnit();
        validateMinUnit(minUnit);
        BigDecimal payRatio = cmd.getPayRatio() == null ? BigDecimal.ONE : cmd.getPayRatio();
        validatePayRatio(payRatio);
        LocalDateTime now = LocalDateTime.now();
        String operator = HrAudit.userIdStr();
        HrLeaveType entity = new HrLeaveType();
        entity.setName(cmd.getName().trim());
        entity.setPaid(cmd.getPaid() == null || cmd.getPaid());
        entity.setPayRatio(payRatio);
        entity.setMinUnit(minUnit);
        entity.setNeedAttachment(cmd.getNeedAttachment() != null && cmd.getNeedAttachment());
        entity.setAnnualQuota(cmd.getAnnualQuota() != null && cmd.getAnnualQuota());
        entity.setRemark(cmd.getRemark());
        entity.setDelFlag(FLAG_OFF);
        entity.setRevision(0);
        entity.setCreateBy(operator);
        entity.setCreateTime(now);
        entity.setUpdateBy(operator);
        entity.setUpdateTime(now);
        return leaveTypeRepository.insert(entity);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(HrLeaveTypeCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("假期类型 id 不能为空");
        }
        HrLeaveType exist = requireExists(cmd.getId());
        // 先读后改：非空才覆盖（照 B0 isNotBlank/isNotNull 防护）
        if (StringUtils.isNotBlank(cmd.getName())) {
            exist.setName(cmd.getName().trim());
        }
        if (cmd.getPaid() != null) {
            exist.setPaid(cmd.getPaid());
        }
        if (cmd.getPayRatio() != null) {
            validatePayRatio(cmd.getPayRatio());
            exist.setPayRatio(cmd.getPayRatio());
        }
        if (StringUtils.isNotBlank(cmd.getMinUnit())) {
            validateMinUnit(cmd.getMinUnit());
            exist.setMinUnit(cmd.getMinUnit());
        }
        if (cmd.getNeedAttachment() != null) {
            exist.setNeedAttachment(cmd.getNeedAttachment());
        }
        if (cmd.getAnnualQuota() != null) {
            exist.setAnnualQuota(cmd.getAnnualQuota());
        }
        if (cmd.getRemark() != null) {
            exist.setRemark(cmd.getRemark());
        }
        // 20261117-chenweihua B4-T4：冻结 DTO 无 revision 字段，null 回退先读值；WHERE revision 乐观锁并发语义保留（冲突仍抛）
        exist.setRevision(cmd.getRevision() != null ? cmd.getRevision() : exist.getRevision());
        exist.setUpdateBy(HrAudit.userIdStr());
        exist.setUpdateTime(LocalDateTime.now());
        if (leaveTypeRepository.updateById(exist) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void remove(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要删除的假期类型");
        }
        leaveTypeRepository.deleteByIds(ids, HrAudit.userIdStr());
    }

    private HrLeaveType requireExists(Long id) {
        if (id == null) {
            throw new ServiceException("假期类型 id 不能为空");
        }
        HrLeaveType exist = leaveTypeRepository.selectById(id);
        if (exist == null) {
            throw new ServiceException(NOT_FOUND);
        }
        return exist;
    }

    /** 20261117-chenweihua：照 B0 validateContractStatus 口径，非白名单值拒绝落库 */
    private void validateMinUnit(String minUnit) {
        if (!MIN_UNITS.contains(minUnit)) {
            throw new ServiceException("最小请假单位非法，应为 halfDay/hour");
        }
    }

    /** 计薪比例 0~1（schema COMMENT 口径） */
    private void validatePayRatio(BigDecimal payRatio) {
        if (payRatio.compareTo(BigDecimal.ZERO) < 0 || payRatio.compareTo(BigDecimal.ONE) > 0) {
            throw new ServiceException("计薪比例须在 0~1 之间");
        }
    }
}
