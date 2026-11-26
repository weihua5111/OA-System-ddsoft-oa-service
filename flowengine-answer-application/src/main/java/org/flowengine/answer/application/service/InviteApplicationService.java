package org.flowengine.answer.application.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.answer.application.dto.InviteVO;
import org.flowengine.answer.application.support.AnswerAssembler;
import org.flowengine.answer.application.support.NoticeSender;
import org.flowengine.answer.domain.common.PageResult;
import org.flowengine.answer.domain.entity.QaInvite;
import org.flowengine.answer.domain.entity.QaQuestion;
import org.flowengine.answer.domain.enums.QuestionStatus;
import org.flowengine.answer.domain.repository.InviteRepository;
import org.flowengine.answer.domain.repository.QuestionRepository;
import org.flowengine.common.core.domain.dto.UserDTO;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.service.UserService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 邀请回答应用服务（Task 8，设计书 §4.3/§4.6）。
 * 20261126-chenweihua：只注入 Repository 端口 + UserService/NoticeSender，
 * 不出现任何 *Mapper（ArchUnit R4）；事务注解只放本层 public 写方法；通知走 NoticeSender afterCommit。
 *
 * <p>规则（brief 逐字）：问题存在且 open；userIds≤20 去重、剔除作者本人
 * （第三人发起时邀请人本人也剔除——不给自己发邀请）；exists 幂等跳过；
 * 逐条 insert(pending) + 逐人通知被邀请人（afterCommit）。
 * myInvites 问题标题/邀请人姓名各一次批量查询组装，禁 N+1。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class InviteApplicationService {

    private final InviteRepository inviteRepository;
    private final QuestionRepository questionRepository;
    private final UserService userService;
    private final NoticeSender noticeSender;

    /** 单次邀请人数上限（设计书 §4.3 InviteController） */
    private static final int INVITE_MAX = 20;
    /** 分页上限（设计书 §4.2 分页一律带上限） */
    private static final int PAGE_SIZE_MAX = 100;
    private static final String NOT_DELETED = "0";
    private static final String STATUS_PENDING = "pending";

    // ==================== 邀请 ====================

    /**
     * 批量邀请回答：仅 open 问题可邀（resolved 已解决、closed 只读均拒）；
     * userIds≤20（原始清单口径）→去重保序→剔除问题作者与邀请人本人→
     * exists 幂等跳过→逐条 insert + 逐人通知（afterCommit 由 NoticeSender 保证）。
     */
    @Transactional(rollbackFor = Exception.class)
    public void invite(Long qid, List<Long> userIds, Long inviterId, String inviterName) {
        if (qid == null) {
            throw new ServiceException("问题ID不能为空");
        }
        if (userIds == null || userIds.isEmpty()) {
            throw new ServiceException("被邀请人不能为空");
        }
        if (userIds.size() > INVITE_MAX) {
            throw new ServiceException("单次最多邀请20人");
        }
        QaQuestion q = questionRepository.selectById(qid);
        if (q == null) {
            throw new ServiceException("问题不存在");
        }
        if (!QuestionStatus.OPEN.getCode().equals(q.getStatus())) {
            throw new ServiceException("仅待解决的问题可邀请回答");
        }

        // 去重保序 + 剔除问题作者本人与邀请人本人（不给自己/提问者发邀请）
        Set<Long> invitees = new LinkedHashSet<>();
        for (Long id : userIds) {
            if (id != null && !id.equals(q.getAuthorId()) && !id.equals(inviterId)) {
                invitees.add(id);
            }
        }
        if (invitees.isEmpty()) {
            return;
        }

        for (Long inviteeId : invitees) {
            // (question_id, invitee_id) 局部唯一：已邀过幂等跳过，零 insert 零通知
            if (inviteRepository.exists(qid, inviteeId)) {
                continue;
            }
            QaInvite invite = new QaInvite();
            invite.setQuestionId(qid);
            invite.setInviterId(inviterId);
            invite.setInviteeId(inviteeId);
            invite.setStatus(STATUS_PENDING);
            invite.setDelFlag(NOT_DELETED);
            invite.setCreateBy(inviterId);
            invite.setCreateTime(LocalDateTime.now());
            inviteRepository.insert(invite);
            noticeSender.sendQuestionNotice(inviterName + " 邀请你回答问题「" + q.getTitle() + "」",
                    inviteeId, inviterId, qid);
        }
    }

    // ==================== 我收到的邀请 ====================

    /** 我收到的邀请分页：问题标题/邀请人姓名各一次批量查询组装，禁 N+1；问题已删标题留空 */
    public PageResult<InviteVO> myInvites(Long userId, int pageNum, int pageSize) {
        if (userId == null) {
            throw new ServiceException("用户ID不能为空");
        }
        int pn = Math.max(1, pageNum);
        int ps = pageSize < 1 ? 10 : Math.min(pageSize, PAGE_SIZE_MAX);
        PageResult<QaInvite> p = inviteRepository.pageByInvitee(userId, pn, ps);
        List<QaInvite> invites = p.getRows();
        if (invites.isEmpty()) {
            return PageResult.empty(pn, ps);
        }

        Set<Long> questionIds = new LinkedHashSet<>();
        Set<Long> inviterIds = new LinkedHashSet<>();
        for (QaInvite i : invites) {
            if (i.getQuestionId() != null) {
                questionIds.add(i.getQuestionId());
            }
            if (i.getInviterId() != null) {
                inviterIds.add(i.getInviterId());
            }
        }
        Map<Long, String> titles = new HashMap<>();
        if (!questionIds.isEmpty()) {
            for (QaQuestion q : questionRepository.selectByIds(new ArrayList<>(questionIds))) {
                titles.put(q.getId(), q.getTitle());
            }
        }
        Map<Long, String> names = userNames(new ArrayList<>(inviterIds));

        List<InviteVO> vos = new ArrayList<>(invites.size());
        for (QaInvite i : invites) {
            InviteVO vo = new InviteVO();
            vo.setId(AnswerAssembler.idStr(i.getId()));
            vo.setQuestionId(AnswerAssembler.idStr(i.getQuestionId()));
            vo.setQuestionTitle(titles.get(i.getQuestionId()));
            vo.setInviterName(names.get(i.getInviterId()));
            vo.setStatus(i.getStatus());
            vo.setCreateTime(AnswerAssembler.formatTime(i.getCreateTime()));
            vos.add(vo);
        }
        return PageResult.of(vos, p.getTotal(), pn, ps);
    }

    // ==================== 私有工具 ====================

    /** 批量姓名（nickName 优先，userName 兜底）：一次 selectListByIds，空集合短路不打库 */
    private Map<Long, String> userNames(List<Long> userIds) {
        Map<Long, String> names = new HashMap<>();
        if (userIds.isEmpty()) {
            return names;
        }
        List<UserDTO> users = userService.selectListByIds(userIds);
        if (users != null) {
            for (UserDTO u : users) {
                names.put(u.getUserId(),
                        StringUtils.hasText(u.getNickName()) ? u.getNickName() : u.getUserName());
            }
        }
        return names;
    }
}
