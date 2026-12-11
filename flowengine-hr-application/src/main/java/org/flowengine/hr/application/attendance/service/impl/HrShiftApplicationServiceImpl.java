package org.flowengine.hr.application.attendance.service.impl;

import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.hr.application.attendance.cmd.HrShiftCmd;
import org.flowengine.hr.application.attendance.query.HrShiftQuery;
import org.flowengine.hr.application.attendance.service.HrShiftApplicationService;
import org.flowengine.hr.application.core.support.HrAudit;
import org.flowengine.hr.application.core.support.HrPages;
import org.flowengine.hr.domain.attendance.entity.HrShift;
import org.flowengine.hr.domain.attendance.repository.HrShiftRepository;
import org.flowengine.domain.model.common.PageResult;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 班次应用服务实现。
 * 上下班/休息时刻 'HH:mm' 无秒字符串格式校验（schema varchar(8) 原样存取口径）；
 * 阈值/弹性分钟非负；先读后改/审计 HrAudit.userIdStr()/乐观锁冲突中文提示照 B0 HrContractApplicationServiceImpl。
 * B4-T4：冻结 DTO 无 revision 字段，编辑 revision 回退先读值；乐观锁并发语义保留（WHERE revision，冲突仍抛）。
 * 校验/缺省/补丁语义收进 HrShift 实体（requireName/requireClock/optionalClock/nonNegativeMinutes/
 * initForCreate/applyUpdateFrom），本服务只留仓储编排与登录态审计取值。
 */
@Service("hrShiftApplicationService")
@RequiredArgsConstructor
public class HrShiftApplicationServiceImpl implements HrShiftApplicationService {

    private final HrShiftRepository shiftRepository;

    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND = "班次不存在或已删除";

    @Override
    public PageResult<HrShift> page(int pageNum, int pageSize, HrShiftQuery query) {
        int num = HrPages.num(pageNum);
        int size = HrPages.size(pageSize);
        HrShift condition = new HrShift();
        if (query != null) {
            condition.setName(query.getName());
        }
        return shiftRepository.selectPage(num, size, condition);
    }

    @Override
    public HrShift detail(Long id) {
        return requireExists(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(HrShiftCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("班次信息不能为空");
        }
        LocalDateTime now = LocalDateTime.now();
        String operator = HrAudit.userIdStr();
        HrShift entity = new HrShift();
        entity.setName(HrShift.requireName(cmd.getName()));
        HrShift.requireWorkWindow(cmd.getWorkStart(), cmd.getWorkEnd());
        entity.setWorkStart(HrShift.requireClock(cmd.getWorkStart(), "上班"));
        entity.setWorkEnd(HrShift.requireClock(cmd.getWorkEnd(), "下班"));
        entity.setFlexMinutes(HrShift.nonNegativeMinutes(cmd.getFlexMinutes(), "弹性分钟数"));
        entity.setBreakStart(HrShift.optionalClock(cmd.getBreakStart(), "休息开始"));
        entity.setBreakEnd(HrShift.optionalClock(cmd.getBreakEnd(), "休息结束"));
        entity.setLateThreshold(HrShift.nonNegativeMinutes(cmd.getLateThreshold(), "迟到阈值"));
        entity.setEarlyThreshold(HrShift.nonNegativeMinutes(cmd.getEarlyThreshold(), "早退阈值"));
        entity.setRemark(cmd.getRemark());
        entity.initForCreate(operator, now);
        return shiftRepository.insert(entity);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(HrShiftCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("班次 id 不能为空");
        }
        HrShift exist = requireExists(cmd.getId());
        // 先读后改：可选时刻空串表示清空（无午休语义）；补丁语义与 revision 回退见 HrShift.applyUpdateFrom
        HrShift patch = new HrShift();
        patch.setName(cmd.getName());
        patch.setWorkStart(cmd.getWorkStart());
        patch.setWorkEnd(cmd.getWorkEnd());
        patch.setFlexMinutes(cmd.getFlexMinutes());
        patch.setBreakStart(cmd.getBreakStart());
        patch.setBreakEnd(cmd.getBreakEnd());
        patch.setLateThreshold(cmd.getLateThreshold());
        patch.setEarlyThreshold(cmd.getEarlyThreshold());
        patch.setRemark(cmd.getRemark());
        patch.setRevision(cmd.getRevision());
        exist.applyUpdateFrom(patch);
        exist.markUpdated(HrAudit.userIdStr(), LocalDateTime.now());
        if (shiftRepository.updateById(exist) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void remove(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要删除的班次");
        }
        shiftRepository.deleteByIds(ids, HrAudit.userIdStr());
    }

    private HrShift requireExists(Long id) {
        if (id == null) {
            throw new ServiceException("班次 id 不能为空");
        }
        HrShift exist = shiftRepository.selectById(id);
        if (exist == null) {
            throw new ServiceException(NOT_FOUND);
        }
        return exist;
    }
}
