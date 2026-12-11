package org.flowengine.hr.application.attendance.service.impl;

import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.hr.application.attendance.cmd.HrLeaveTypeCmd;
import org.flowengine.hr.application.attendance.query.HrLeaveTypeQuery;
import org.flowengine.hr.application.attendance.service.HrLeaveTypeApplicationService;
import org.flowengine.hr.application.core.support.HrAudit;
import org.flowengine.hr.application.core.support.HrPages;
import org.flowengine.hr.domain.attendance.entity.HrLeaveType;
import org.flowengine.hr.domain.attendance.repository.HrLeaveTypeRepository;
import org.flowengine.domain.model.common.PageResult;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 假期类型应用服务实现。
 * minUnit 白名单 halfDay/hour（前端 attendance.ts minUnit union）；
 * payRatio 计薪比例 0~1（schema numeric(5,2) COMMENT 口径，病假 0.6 为演示制度值）；
 * 缺省值照 schema DEFAULT（paid true/payRatio 1/minUnit halfDay/needAttachment false/annualQuota false）；
 * 先读后改/审计/乐观锁照 B0。
 * B4-T4：冻结 DTO 无 revision 字段，编辑 revision 回退先读值；乐观锁并发语义保留（WHERE revision，冲突仍抛）。
 * 白名单/比例校验/缺省/补丁语义收进 HrLeaveType 实体（requireName/defaultMinUnit/requireMinUnit/
 * requirePayRatio/initForCreate/applyUpdateFrom），本服务只留仓储编排与登录态审计取值。
 */
@Service("hrLeaveTypeApplicationService")
@RequiredArgsConstructor
public class HrLeaveTypeApplicationServiceImpl implements HrLeaveTypeApplicationService {

    private final HrLeaveTypeRepository leaveTypeRepository;

    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND = "假期类型不存在或已删除";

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
        LocalDateTime now = LocalDateTime.now();
        String operator = HrAudit.userIdStr();
        HrLeaveType entity = new HrLeaveType();
        entity.setName(HrLeaveType.requireName(cmd.getName()));
        String minUnit = HrLeaveType.defaultMinUnit(cmd.getMinUnit());
        HrLeaveType.requireMinUnit(minUnit);
        BigDecimal payRatio = cmd.getPayRatio() == null ? BigDecimal.ONE : cmd.getPayRatio();
        HrLeaveType.requirePayRatio(payRatio);
        entity.setPaid(cmd.getPaid());
        entity.setPayRatio(payRatio);
        entity.setMinUnit(minUnit);
        entity.setNeedAttachment(cmd.getNeedAttachment());
        entity.setAnnualQuota(cmd.getAnnualQuota());
        entity.setRemark(cmd.getRemark());
        entity.initForCreate(operator, now);
        return leaveTypeRepository.insert(entity);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(HrLeaveTypeCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("假期类型 id 不能为空");
        }
        HrLeaveType exist = requireExists(cmd.getId());
        // 先读后改：非空才覆盖（照 B0 isNotBlank/isNotNull 防护）；补丁语义与 revision 回退见 HrLeaveType.applyUpdateFrom
        HrLeaveType patch = new HrLeaveType();
        patch.setName(cmd.getName());
        patch.setPaid(cmd.getPaid());
        patch.setPayRatio(cmd.getPayRatio());
        patch.setMinUnit(cmd.getMinUnit());
        patch.setNeedAttachment(cmd.getNeedAttachment());
        patch.setAnnualQuota(cmd.getAnnualQuota());
        patch.setRemark(cmd.getRemark());
        patch.setRevision(cmd.getRevision());
        exist.applyUpdateFrom(patch);
        exist.markUpdated(HrAudit.userIdStr(), LocalDateTime.now());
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
}
