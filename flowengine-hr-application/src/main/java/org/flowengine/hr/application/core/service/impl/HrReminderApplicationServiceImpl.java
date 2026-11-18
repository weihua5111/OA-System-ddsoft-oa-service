package org.flowengine.hr.application.core.service.impl;

import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.hr.application.core.cmd.HrReminderCmd;
import org.flowengine.hr.application.core.query.HrReminderQuery;
import org.flowengine.hr.application.core.service.HrReminderApplicationService;
import org.flowengine.hr.application.core.support.HrAudit;
import org.flowengine.hr.application.core.support.HrDates;
import org.flowengine.hr.application.core.support.HrPages;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.core.entity.HrReminder;
import org.flowengine.hr.domain.core.repository.HrReminderRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 提醒应用服务实现。
 * 20261117-chenweihua：text 映射实体 content 列；kind/userId 创建后不可迁移；
 * 自动生成扫描属 T6，B0 提供 CRUD 与 handled 标记。
 * 20261117-chenweihua B4-T4：冻结 DTO 无 revision 字段，编辑 revision 回退先读值；乐观锁并发语义保留（WHERE revision，冲突仍抛）。
 */
@Service("hrReminderApplicationService")
@RequiredArgsConstructor
public class HrReminderApplicationServiceImpl implements HrReminderApplicationService {

    private final HrReminderRepository reminderRepository;

    private static final String FLAG_OFF = "0";
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND = "提醒不存在或已删除";

    @Override
    public PageResult<HrReminder> page(int pageNum, int pageSize, HrReminderQuery query) {
        int num = HrPages.num(pageNum);
        int size = HrPages.size(pageSize);
        HrReminder condition = new HrReminder();
        if (query != null) {
            condition.setKind(query.getKind());
            condition.setUserId(query.getUserId());
            condition.setUserName(query.getUserName());
            condition.setHandled(query.getHandled());
        }
        return reminderRepository.selectPage(num, size, condition);
    }

    @Override
    public HrReminder detail(Long id) {
        return requireExists(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(HrReminderCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("提醒信息不能为空");
        }
        if (StringUtils.isBlank(cmd.getKind())) {
            throw new ServiceException("请选择提醒类型");
        }
        if (cmd.getUserId() == null) {
            throw new ServiceException("请选择关联员工");
        }
        LocalDateTime now = LocalDateTime.now();
        String operator = HrAudit.userIdStr();
        HrReminder entity = new HrReminder();
        entity.setKind(cmd.getKind());
        entity.setUserId(cmd.getUserId());
        entity.setUserName(cmd.getUserName());
        entity.setDueDate(HrDates.parse(cmd.getDueDate(), "到期"));
        entity.setContent(cmd.getText());
        entity.setHandled(cmd.getHandled() != null ? cmd.getHandled() : Boolean.FALSE);
        entity.setRemark(cmd.getRemark());
        entity.setDelFlag(FLAG_OFF);
        entity.setRevision(0);
        entity.setCreateBy(operator);
        entity.setCreateTime(now);
        entity.setUpdateBy(operator);
        entity.setUpdateTime(now);
        return reminderRepository.insert(entity);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(HrReminderCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("提醒 id 不能为空");
        }
        HrReminder exist = requireExists(cmd.getId());
        // 先读后改：不碰 kind/userId
        if (cmd.getUserName() != null) {
            exist.setUserName(cmd.getUserName());
        }
        if (cmd.getDueDate() != null) {
            exist.setDueDate(HrDates.parse(cmd.getDueDate(), "到期"));
        }
        if (cmd.getText() != null) {
            exist.setContent(cmd.getText());
        }
        if (cmd.getHandled() != null) {
            exist.setHandled(cmd.getHandled());
        }
        if (cmd.getRemark() != null) {
            exist.setRemark(cmd.getRemark());
        }
        // 20261117-chenweihua B4-T4：冻结 DTO 无 revision 字段，null 回退先读值；WHERE revision 乐观锁并发语义保留（冲突仍抛）
        exist.setRevision(cmd.getRevision() != null ? cmd.getRevision() : exist.getRevision());
        exist.setUpdateBy(HrAudit.userIdStr());
        exist.setUpdateTime(LocalDateTime.now());
        if (reminderRepository.updateById(exist) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void remove(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要删除的提醒");
        }
        reminderRepository.deleteByIds(ids, HrAudit.userIdStr());
    }

    private HrReminder requireExists(Long id) {
        if (id == null) {
            throw new ServiceException("提醒 id 不能为空");
        }
        HrReminder exist = reminderRepository.selectById(id);
        if (exist == null) {
            throw new ServiceException(NOT_FOUND);
        }
        return exist;
    }
}