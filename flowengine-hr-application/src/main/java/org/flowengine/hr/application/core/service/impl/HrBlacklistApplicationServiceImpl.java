package org.flowengine.hr.application.core.service.impl;

import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.hr.application.core.cmd.HrBlacklistCmd;
import org.flowengine.hr.application.core.query.HrBlacklistQuery;
import org.flowengine.hr.application.core.service.HrBlacklistApplicationService;
import org.flowengine.hr.application.core.support.HrAudit;
import org.flowengine.hr.application.core.support.HrPages;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.core.entity.HrBlacklist;
import org.flowengine.hr.domain.core.repository.HrBlacklistRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 人事黑名单应用服务实现。
 * 20261117-chenweihua：name/reason 必填（照 partner 黑名单校验风格）；attachments JSON 整块透传。
 * 20261117-chenweihua B4-T4：冻结 DTO 无 revision 字段，编辑 revision 回退先读值；乐观锁并发语义保留（WHERE revision，冲突仍抛）。
 */
@Service("hrBlacklistApplicationService")
@RequiredArgsConstructor
public class HrBlacklistApplicationServiceImpl implements HrBlacklistApplicationService {

    private final HrBlacklistRepository blacklistRepository;

    private static final String FLAG_OFF = "0";
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND = "黑名单记录不存在或已删除";

    @Override
    public PageResult<HrBlacklist> page(int pageNum, int pageSize, HrBlacklistQuery query) {
        int num = HrPages.num(pageNum);
        int size = HrPages.size(pageSize);
        HrBlacklist condition = new HrBlacklist();
        if (query != null) {
            condition.setName(query.getName());
            condition.setPhone(query.getPhone());
        }
        return blacklistRepository.selectPage(num, size, condition);
    }

    @Override
    public HrBlacklist detail(Long id) {
        return requireExists(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(HrBlacklistCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("黑名单信息不能为空");
        }
        validateRequired(cmd);
        LocalDateTime now = LocalDateTime.now();
        String operator = HrAudit.userIdStr();
        HrBlacklist entity = new HrBlacklist();
        entity.setName(cmd.getName().trim());
        entity.setPhone(cmd.getPhone());
        entity.setReason(cmd.getReason().trim());
        entity.setAttachments(cmd.getAttachments());
        entity.setRemark(cmd.getRemark());
        entity.setDelFlag(FLAG_OFF);
        entity.setRevision(0);
        entity.setCreateBy(operator);
        entity.setCreateTime(now);
        entity.setUpdateBy(operator);
        entity.setUpdateTime(now);
        return blacklistRepository.insert(entity);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(HrBlacklistCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("黑名单记录 id 不能为空");
        }
        HrBlacklist exist = requireExists(cmd.getId());
        validateRequired(cmd);
        // 先读后改：只覆盖可改字段
        exist.setName(cmd.getName().trim());
        exist.setReason(cmd.getReason().trim());
        if (cmd.getPhone() != null) {
            exist.setPhone(cmd.getPhone());
        }
        if (cmd.getAttachments() != null) {
            exist.setAttachments(cmd.getAttachments());
        }
        if (cmd.getRemark() != null) {
            exist.setRemark(cmd.getRemark());
        }
        // 20261117-chenweihua B4-T4：冻结 DTO 无 revision 字段，null 回退先读值；WHERE revision 乐观锁并发语义保留（冲突仍抛）
        exist.setRevision(cmd.getRevision() != null ? cmd.getRevision() : exist.getRevision());
        exist.setUpdateBy(HrAudit.userIdStr());
        exist.setUpdateTime(LocalDateTime.now());
        if (blacklistRepository.updateById(exist) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void remove(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要删除的黑名单记录");
        }
        blacklistRepository.deleteByIds(ids, HrAudit.userIdStr());
    }

    private HrBlacklist requireExists(Long id) {
        if (id == null) {
            throw new ServiceException("黑名单记录 id 不能为空");
        }
        HrBlacklist exist = blacklistRepository.selectById(id);
        if (exist == null) {
            throw new ServiceException(NOT_FOUND);
        }
        return exist;
    }

    private void validateRequired(HrBlacklistCmd cmd) {
        if (StringUtils.isBlank(cmd.getName())) {
            throw new ServiceException("请填写姓名");
        }
        if (StringUtils.isBlank(cmd.getReason())) {
            throw new ServiceException("请填写列入原因");
        }
    }
}