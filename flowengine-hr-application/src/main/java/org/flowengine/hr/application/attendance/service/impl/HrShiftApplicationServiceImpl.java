package org.flowengine.hr.application.attendance.service.impl;

import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.hr.application.attendance.cmd.HrShiftCmd;
import org.flowengine.hr.application.attendance.query.HrShiftQuery;
import org.flowengine.hr.application.attendance.service.HrShiftApplicationService;
import org.flowengine.hr.application.core.support.HrAudit;
import org.flowengine.hr.application.core.support.HrPages;
import org.flowengine.hr.domain.attendance.entity.HrShift;
import org.flowengine.hr.domain.attendance.repository.HrShiftRepository;
import org.flowengine.hr.domain.common.PageResult;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.regex.Pattern;

/**
 * 班次应用服务实现。
 * 20261117-chenweihua：上下班/休息时刻 'HH:mm' 无秒字符串格式校验（schema varchar(8) 原样存取口径）；
 * 阈值/弹性分钟非负；先读后改/审计 HrAudit.userIdStr()/乐观锁冲突中文提示照 B0 HrContractApplicationServiceImpl。
 * 20261117-chenweihua B4-T4：冻结 DTO 无 revision 字段，编辑 revision 回退先读值；乐观锁并发语义保留（WHERE revision，冲突仍抛）。
 */
@Service("hrShiftApplicationService")
@RequiredArgsConstructor
public class HrShiftApplicationServiceImpl implements HrShiftApplicationService {

    private final HrShiftRepository shiftRepository;

    private static final String FLAG_OFF = "0";
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND = "班次不存在或已删除";
    /** HH:mm 无秒时刻（前端 HrShift.workStart 等字段口径，种子 '09:00'） */
    private static final Pattern CLOCK = Pattern.compile("^([01]\\d|2[0-3]):[0-5]\\d$");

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
        if (StringUtils.isBlank(cmd.getName())) {
            throw new ServiceException("请填写班次名称");
        }
        if (StringUtils.isBlank(cmd.getWorkStart()) || StringUtils.isBlank(cmd.getWorkEnd())) {
            throw new ServiceException("请填写上下班时间");
        }
        LocalDateTime now = LocalDateTime.now();
        String operator = HrAudit.userIdStr();
        HrShift entity = new HrShift();
        entity.setName(cmd.getName().trim());
        entity.setWorkStart(validateClock(cmd.getWorkStart(), "上班"));
        entity.setWorkEnd(validateClock(cmd.getWorkEnd(), "下班"));
        entity.setFlexMinutes(nonNegative(cmd.getFlexMinutes(), "弹性分钟数"));
        entity.setBreakStart(optionalClock(cmd.getBreakStart(), "休息开始"));
        entity.setBreakEnd(optionalClock(cmd.getBreakEnd(), "休息结束"));
        entity.setLateThreshold(nonNegative(cmd.getLateThreshold(), "迟到阈值"));
        entity.setEarlyThreshold(nonNegative(cmd.getEarlyThreshold(), "早退阈值"));
        entity.setRemark(cmd.getRemark());
        entity.setDelFlag(FLAG_OFF);
        entity.setRevision(0);
        entity.setCreateBy(operator);
        entity.setCreateTime(now);
        entity.setUpdateBy(operator);
        entity.setUpdateTime(now);
        return shiftRepository.insert(entity);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(HrShiftCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("班次 id 不能为空");
        }
        HrShift exist = requireExists(cmd.getId());
        // 先读后改：可选时刻空串表示清空（无午休语义）
        if (StringUtils.isNotBlank(cmd.getName())) {
            exist.setName(cmd.getName().trim());
        }
        if (StringUtils.isNotBlank(cmd.getWorkStart())) {
            exist.setWorkStart(validateClock(cmd.getWorkStart(), "上班"));
        }
        if (StringUtils.isNotBlank(cmd.getWorkEnd())) {
            exist.setWorkEnd(validateClock(cmd.getWorkEnd(), "下班"));
        }
        if (cmd.getFlexMinutes() != null) {
            exist.setFlexMinutes(nonNegative(cmd.getFlexMinutes(), "弹性分钟数"));
        }
        if (cmd.getBreakStart() != null) {
            exist.setBreakStart(optionalClock(cmd.getBreakStart(), "休息开始"));
        }
        if (cmd.getBreakEnd() != null) {
            exist.setBreakEnd(optionalClock(cmd.getBreakEnd(), "休息结束"));
        }
        if (cmd.getLateThreshold() != null) {
            exist.setLateThreshold(nonNegative(cmd.getLateThreshold(), "迟到阈值"));
        }
        if (cmd.getEarlyThreshold() != null) {
            exist.setEarlyThreshold(nonNegative(cmd.getEarlyThreshold(), "早退阈值"));
        }
        if (cmd.getRemark() != null) {
            exist.setRemark(cmd.getRemark());
        }
        // 20261117-chenweihua B4-T4：冻结 DTO 无 revision 字段，null 回退先读值；WHERE revision 乐观锁并发语义保留（冲突仍抛）
        exist.setRevision(cmd.getRevision() != null ? cmd.getRevision() : exist.getRevision());
        exist.setUpdateBy(HrAudit.userIdStr());
        exist.setUpdateTime(LocalDateTime.now());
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

    /** HH:mm 校验：非法格式翻译成中文业务异常（照 HrDates.parse 口径） */
    private String validateClock(String raw, String label) {
        String v = raw.trim();
        if (!CLOCK.matcher(v).matches()) {
            throw new ServiceException(label + "时间格式非法，应为 HH:mm：" + raw);
        }
        return v;
    }

    /** 可选时刻：空白 → null（无午休），非空必校验 */
    private String optionalClock(String raw, String label) {
        return StringUtils.isBlank(raw) ? null : validateClock(raw, label);
    }

    /** 分钟数缺省 0（DB DEFAULT 0 口径），负数拒绝 */
    private Integer nonNegative(Integer value, String label) {
        if (value == null) {
            return 0;
        }
        if (value < 0) {
            throw new ServiceException(label + "不能为负数");
        }
        return value;
    }
}
