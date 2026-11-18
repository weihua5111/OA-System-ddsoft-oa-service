package org.flowengine.hr.application.core.service.impl;

import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.hr.application.core.cmd.HrRewardPunishmentCmd;
import org.flowengine.hr.application.core.query.HrRewardPunishmentQuery;
import org.flowengine.hr.application.core.service.HrRewardPunishmentApplicationService;
import org.flowengine.hr.application.core.support.HrAudit;
import org.flowengine.hr.application.core.support.HrDates;
import org.flowengine.hr.application.core.support.HrPages;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.core.entity.HrRewardPunishment;
import org.flowengine.hr.domain.core.repository.HrRewardPunishmentRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 奖惩单应用服务实现。
 * 20261117-chenweihua：kind 必须 reward/punishment；单据审批字段服务端维护（创建置 draft）；
 * userId 归属不可迁移。
 * 20261117-chenweihua B4-T4：冻结 DTO 无 revision 字段，编辑 revision 回退先读值；乐观锁并发语义保留（WHERE revision，冲突仍抛）。
 */
@Service("hrRewardPunishmentApplicationService")
@RequiredArgsConstructor
public class HrRewardPunishmentApplicationServiceImpl implements HrRewardPunishmentApplicationService {

    private final HrRewardPunishmentRepository rewardPunishmentRepository;

    private static final String FLAG_OFF = "0";
    private static final String DOC_DRAFT = "draft";
    private static final String KIND_REWARD = "reward";
    private static final String KIND_PUNISHMENT = "punishment";
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND = "奖惩记录不存在或已删除";

    @Override
    public PageResult<HrRewardPunishment> page(int pageNum, int pageSize, HrRewardPunishmentQuery query) {
        int num = HrPages.num(pageNum);
        int size = HrPages.size(pageSize);
        HrRewardPunishment condition = new HrRewardPunishment();
        if (query != null) {
            condition.setUserId(query.getUserId());
            condition.setKind(query.getKind());
            condition.setCategory(query.getCategory());
            condition.setApprovalStatus(query.getStatus());
        }
        return rewardPunishmentRepository.selectPage(num, size, condition);
    }

    @Override
    public HrRewardPunishment detail(Long id) {
        return requireExists(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(HrRewardPunishmentCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("奖惩信息不能为空");
        }
        if (cmd.getUserId() == null) {
            throw new ServiceException("请选择员工");
        }
        validateKind(cmd.getKind());
        LocalDateTime now = LocalDateTime.now();
        String operator = HrAudit.userIdStr();
        HrRewardPunishment entity = new HrRewardPunishment();
        entity.setUserId(cmd.getUserId());
        entity.setKind(cmd.getKind());
        entity.setCategory(cmd.getCategory());
        entity.setAmount(cmd.getAmount());
        entity.setLevel(cmd.getLevel());
        entity.setReason(cmd.getReason());
        entity.setEffectDate(HrDates.parse(cmd.getEffectDate(), "生效"));
        entity.setAttachments(cmd.getAttachments());
        entity.setRemark(cmd.getRemark());
        entity.setApprovalStatus(DOC_DRAFT);
        entity.setDelFlag(FLAG_OFF);
        entity.setRevision(0);
        entity.setCreateBy(operator);
        entity.setCreateTime(now);
        entity.setUpdateBy(operator);
        entity.setUpdateTime(now);
        return rewardPunishmentRepository.insert(entity);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(HrRewardPunishmentCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("奖惩记录 id 不能为空");
        }
        HrRewardPunishment exist = requireExists(cmd.getId());
        // 先读后改：不碰 userId/审批字段
        if (StringUtils.isNotBlank(cmd.getKind())) {
            validateKind(cmd.getKind());
            exist.setKind(cmd.getKind());
        }
        if (cmd.getCategory() != null) {
            exist.setCategory(cmd.getCategory());
        }
        if (cmd.getAmount() != null) {
            exist.setAmount(cmd.getAmount());
        }
        if (cmd.getLevel() != null) {
            exist.setLevel(cmd.getLevel());
        }
        if (cmd.getReason() != null) {
            exist.setReason(cmd.getReason());
        }
        if (cmd.getEffectDate() != null) {
            exist.setEffectDate(HrDates.parse(cmd.getEffectDate(), "生效"));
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
        if (rewardPunishmentRepository.updateById(exist) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void remove(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要删除的奖惩记录");
        }
        rewardPunishmentRepository.deleteByIds(ids, HrAudit.userIdStr());
    }

    private HrRewardPunishment requireExists(Long id) {
        if (id == null) {
            throw new ServiceException("奖惩记录 id 不能为空");
        }
        HrRewardPunishment exist = rewardPunishmentRepository.selectById(id);
        if (exist == null) {
            throw new ServiceException(NOT_FOUND);
        }
        return exist;
    }

    private void validateKind(String kind) {
        if (!KIND_REWARD.equals(kind) && !KIND_PUNISHMENT.equals(kind)) {
            throw new ServiceException("奖惩类别非法，应为 reward 或 punishment");
        }
    }
}