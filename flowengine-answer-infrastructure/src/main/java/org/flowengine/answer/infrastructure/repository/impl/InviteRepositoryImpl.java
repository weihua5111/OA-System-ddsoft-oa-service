package org.flowengine.answer.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.answer.domain.common.PageResult;
import org.flowengine.answer.domain.entity.QaInvite;
import org.flowengine.answer.domain.repository.InviteRepository;
import org.flowengine.answer.infrastructure.mapper.QaInviteMapper;
import org.flowengine.answer.infrastructure.persistence.QaInvitePO;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;

/**
 * 邀请回答仓储实现。
 * 20261126-chenweihua：(question_id, invitee_id) 局部唯一防重复邀请；
 * 被邀请人回答后 markAnswered 置 status='answered'。
 */
@Slf4j
@RequiredArgsConstructor
@Repository
public class InviteRepositoryImpl implements InviteRepository {

    private final QaInviteMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    /** 邀请状态：已回答（迁移默认 pending） */
    private static final String ANSWERED = "answered";

    @Override
    public boolean insertIfAbsent(QaInvite i) {
        QaInvitePO po = toPO(i);
        po.setId(IdWorker.getId());
        int rows = mapper.insertIgnore(po);
        if (rows == 1) {
            i.setId(po.getId());
        }
        return rows == 1;
    }

    @Override
    public boolean exists(Long questionId, Long inviteeId) {
        LambdaQueryWrapper<QaInvitePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(QaInvitePO::getQuestionId, questionId)
                .eq(QaInvitePO::getInviteeId, inviteeId)
                .eq(QaInvitePO::getDelFlag, NOT_DELETED);
        Long count = mapper.selectCount(wrapper);
        return count != null && count > 0;
    }

    @Override
    public int markAnswered(Long questionId, Long inviteeId) {
        LambdaUpdateWrapper<QaInvitePO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(QaInvitePO::getQuestionId, questionId)
                .eq(QaInvitePO::getInviteeId, inviteeId)
                .eq(QaInvitePO::getDelFlag, NOT_DELETED)
                .set(QaInvitePO::getStatus, ANSWERED)
                .set(QaInvitePO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public PageResult<QaInvite> pageByInvitee(Long inviteeId, int pageNum, int pageSize) {
        LambdaQueryWrapper<QaInvitePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(QaInvitePO::getInviteeId, inviteeId)
                .eq(QaInvitePO::getDelFlag, NOT_DELETED)
                .orderByDesc(QaInvitePO::getCreateTime);
        Page<QaInvitePO> p = mapper.selectPage(new Page<>(pageNum, Math.min(pageSize, 100)), wrapper);
        return PageResult.of(p.getRecords().stream().map(this::toDomain).toList(),
                p.getTotal(), pageNum, pageSize);
    }

    @Override
    public int softDeleteByQuestionId(Long questionId) {
        LambdaUpdateWrapper<QaInvitePO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(QaInvitePO::getQuestionId, questionId)
                .eq(QaInvitePO::getDelFlag, NOT_DELETED)
                .set(QaInvitePO::getDelFlag, DELETED)
                .set(QaInvitePO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    private QaInvite toDomain(QaInvitePO po) {
        if (po == null) {
            return null;
        }
        QaInvite i = new QaInvite();
        i.setId(po.getId());
        i.setQuestionId(po.getQuestionId());
        i.setInviterId(po.getInviterId());
        i.setInviteeId(po.getInviteeId());
        i.setStatus(po.getStatus());
        i.setTenantId(po.getTenantId());
        i.setDelFlag(po.getDelFlag());
        i.setCreateBy(po.getCreateBy());
        i.setCreateTime(po.getCreateTime());
        i.setUpdateBy(po.getUpdateBy());
        i.setUpdateTime(po.getUpdateTime());
        return i;
    }

    private QaInvitePO toPO(QaInvite i) {
        QaInvitePO po = new QaInvitePO();
        po.setId(i.getId());
        po.setQuestionId(i.getQuestionId());
        po.setInviterId(i.getInviterId());
        po.setInviteeId(i.getInviteeId());
        po.setStatus(i.getStatus());
        po.setTenantId(i.getTenantId());
        po.setDelFlag(i.getDelFlag());
        po.setCreateBy(i.getCreateBy());
        po.setCreateTime(i.getCreateTime());
        po.setUpdateBy(i.getUpdateBy());
        po.setUpdateTime(i.getUpdateTime());
        return po;
    }
}
