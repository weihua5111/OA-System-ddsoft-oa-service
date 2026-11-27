package org.flowengine.answer.application.service;

import org.flowengine.answer.application.dto.InviteVO;
import org.flowengine.answer.application.support.NoticeSender;
import org.flowengine.answer.domain.common.PageResult;
import org.flowengine.answer.domain.entity.QaInvite;
import org.flowengine.answer.domain.entity.QaQuestion;
import org.flowengine.answer.domain.repository.InviteRepository;
import org.flowengine.answer.domain.repository.QuestionRepository;
import org.flowengine.common.core.domain.dto.UserDTO;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 邀请应用服务测试（Task 8）。
 * 20261126-chenweihua：纯 Mockito 单测，mock 仓储端口与 UserService/NoticeSender，不触库不触容器。
 * brief 钉死：邀请&gt;20 抛 / 重复邀请 exists 幂等跳过（零 insert 零通知）；
 * 补：closed/resolved 禁邀、去重+剔除作者本人与邀请人本人、逐条通知被邀请人、
 * myInvites 问题标题/邀请人姓名各一次批量查询（禁 N+1）。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@DisplayName("邀请应用服务")
class InviteApplicationServiceTest {

    @Mock
    private InviteRepository inviteRepository;
    @Mock
    private QuestionRepository questionRepository;
    @Mock
    private UserService userService;
    @Mock
    private NoticeSender noticeSender;

    private InviteApplicationService service;

    private static final Long QID = 501L;
    private static final Long QID2 = 502L;
    private static final Long ASKER = 9L;
    private static final Long INVITEE1 = 7L;
    private static final Long INVITEE2 = 8L;

    @BeforeEach
    void setUp() {
        service = new InviteApplicationService(inviteRepository, questionRepository,
                userService, noticeSender);
    }

    // ==================== 夹具 ====================

    private static QaQuestion question(Long id, String title) {
        QaQuestion q = new QaQuestion();
        q.setId(id);
        q.setTitle(title);
        q.setAuthorId(ASKER);
        q.setStatus("open");
        return q;
    }

    private static QaInvite invite(Long id, Long qid, Long inviterId, String status) {
        QaInvite i = new QaInvite();
        i.setId(id);
        i.setQuestionId(qid);
        i.setInviterId(inviterId);
        i.setInviteeId(INVITEE1);
        i.setStatus(status);
        i.setCreateTime(LocalDateTime.of(2026, 11, 26, 12, 0, 0));
        return i;
    }

    private static UserDTO user(Long id, String nickName) {
        UserDTO u = new UserDTO();
        u.setUserId(id);
        u.setNickName(nickName);
        return u;
    }

    // ==================== invite ====================

    @Test
    @DisplayName("invite 成功：去重+剔除作者本人，逐条 insert(pending) + 逐人通知（afterCommit 走 NoticeSender）")
    void inviteDedupSkipsAuthorAndNotifiesEach() {
        when(questionRepository.selectById(QID)).thenReturn(question(QID, "如何报销差旅费"));
        when(inviteRepository.insertIfAbsent(any())).thenReturn(true);

        service.invite(QID, List.of(ASKER, INVITEE1, INVITEE1, INVITEE2), ASKER, "张三");

        ArgumentCaptor<QaInvite> captor = ArgumentCaptor.forClass(QaInvite.class);
        verify(inviteRepository, times(2)).insertIfAbsent(captor.capture());
        List<Long> invitees = captor.getAllValues().stream().map(QaInvite::getInviteeId).toList();
        assertEquals(List.of(INVITEE1, INVITEE2), invitees);
        for (QaInvite saved : captor.getAllValues()) {
            assertEquals(QID, saved.getQuestionId());
            assertEquals(ASKER, saved.getInviterId());
            assertEquals("pending", saved.getStatus());
            assertEquals("0", saved.getDelFlag());
            assertEquals(ASKER, saved.getCreateBy());
            assertNotNull(saved.getCreateTime());
        }
        verify(noticeSender).sendQuestionNotice(anyString(), eq(INVITEE1), eq(ASKER), eq(QID));
        verify(noticeSender).sendQuestionNotice(anyString(), eq(INVITEE2), eq(ASKER), eq(QID));
        verify(noticeSender, never()).sendQuestionNotice(anyString(), eq(ASKER), anyLong(), anyLong());
    }

    @Test
    @DisplayName("invite >20 人拒绝：抛 ServiceException，零落库零通知（brief）")
    void inviteMoreThan20Rejected() {
        List<Long> tooMany = new ArrayList<>();
        for (long i = 1; i <= 21; i++) {
            tooMany.add(i);
        }

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.invite(QID, tooMany, ASKER, "张三"));
        assertEquals("单次最多邀请20人", ex.getMessage());
        verifyNoInteractions(inviteRepository, noticeSender);
    }

    @Test
    @DisplayName("invite 重复邀请幂等：insertIfAbsent=false 跳过通知，新人正常邀请（brief）")
    void inviteDuplicateIdempotentSkip() {
        when(questionRepository.selectById(QID)).thenReturn(question(QID, "如何报销差旅费"));
        // ON CONFLICT DO NOTHING：已邀返回 false，新人返回 true
        when(inviteRepository.insertIfAbsent(any())).thenReturn(false, true);

        service.invite(QID, List.of(INVITEE1, INVITEE2), ASKER, "张三");

        ArgumentCaptor<QaInvite> captor = ArgumentCaptor.forClass(QaInvite.class);
        verify(inviteRepository, times(2)).insertIfAbsent(captor.capture());
        assertEquals(INVITEE2, captor.getValue().getInviteeId());
        verify(noticeSender, times(1)).sendQuestionNotice(anyString(), eq(INVITEE2), eq(ASKER), eq(QID));
        verify(noticeSender, never()).sendQuestionNotice(anyString(), eq(INVITEE1), anyLong(), anyLong());
    }

    @Test
    @DisplayName("invite 问题不存在/closed/resolved 拒绝：仅 open 可邀，均零落库")
    void inviteNonOpenQuestionRejected() {
        when(questionRepository.selectById(QID)).thenReturn(null);
        assertThrows(ServiceException.class,
                () -> service.invite(QID, List.of(INVITEE1), ASKER, "张三"));

        QaQuestion closed = question(QID, "如何报销差旅费");
        closed.setStatus("closed");
        when(questionRepository.selectById(QID)).thenReturn(closed);
        assertThrows(ServiceException.class,
                () -> service.invite(QID, List.of(INVITEE1), ASKER, "张三"));

        QaQuestion resolved = question(QID, "如何报销差旅费");
        resolved.setStatus("resolved");
        when(questionRepository.selectById(QID)).thenReturn(resolved);
        assertThrows(ServiceException.class,
                () -> service.invite(QID, List.of(INVITEE1), ASKER, "张三"));

        assertThrows(ServiceException.class,
                () -> service.invite(null, List.of(INVITEE1), ASKER, "张三"));
        verifyNoInteractions(inviteRepository, noticeSender);
    }

    @Test
    @DisplayName("invite userIds 空拒绝；过滤后只剩本人则安静返回（零 insert 零通知）")
    void inviteEmptyOrOnlySelfNoop() {
        assertThrows(ServiceException.class, () -> service.invite(QID, null, ASKER, "张三"));
        assertThrows(ServiceException.class, () -> service.invite(QID, List.of(), ASKER, "张三"));

        when(questionRepository.selectById(QID)).thenReturn(question(QID, "如何报销差旅费"));
        service.invite(QID, List.of(ASKER, ASKER), ASKER, "张三");

        verify(inviteRepository, never()).insertIfAbsent(any(QaInvite.class));
        verifyNoInteractions(noticeSender);
    }

    @Test
    @DisplayName("invite 第三人发起：问题作者与邀请人本人均被剔除，不给自己/提问者发邀请")
    void inviteByThirdPartySkipsAuthorAndSelf() {
        when(questionRepository.selectById(QID)).thenReturn(question(QID, "如何报销差旅费"));
        when(inviteRepository.insertIfAbsent(any())).thenReturn(true);

        service.invite(QID, List.of(ASKER, INVITEE1, INVITEE2), INVITEE1, "李四");

        ArgumentCaptor<QaInvite> captor = ArgumentCaptor.forClass(QaInvite.class);
        verify(inviteRepository, times(1)).insertIfAbsent(captor.capture());
        assertEquals(INVITEE2, captor.getValue().getInviteeId());
        assertEquals(INVITEE1, captor.getValue().getInviterId());
        verify(noticeSender, times(1)).sendQuestionNotice(anyString(), eq(INVITEE2), eq(INVITEE1), eq(QID));
    }

    // ==================== myInvites：批量组装禁 N+1 ====================

    @Test
    @DisplayName("myInvites 批量组装：问题标题/邀请人姓名各一次批量查询，pageSize 上限 100")
    void myInvitesAssemblesInBatch() {
        QaInvite i1 = invite(801L, QID, ASKER, "pending");
        QaInvite i2 = invite(802L, QID2, INVITEE2, "answered");
        when(inviteRepository.pageByInvitee(INVITEE1, 1, 100))
                .thenReturn(PageResult.of(List.of(i1, i2), 2, 1, 100));
        when(questionRepository.selectByIds(anyList()))
                .thenReturn(List.of(question(QID, "如何报销差旅费"), question(QID2, "年假怎么算")));
        when(userService.selectListByIds(anyList()))
                .thenReturn(List.of(user(ASKER, "张三"), user(INVITEE2, "王五")));

        PageResult<InviteVO> result = service.myInvites(INVITEE1, 1, 500);

        assertEquals(2, result.getRows().size());
        InviteVO vo1 = result.getRows().get(0);
        assertEquals("801", vo1.getId());
        assertEquals("501", vo1.getQuestionId());
        assertEquals("如何报销差旅费", vo1.getQuestionTitle());
        assertEquals("张三", vo1.getInviterName());
        assertEquals("pending", vo1.getStatus());
        assertEquals("2026-11-26 12:00:00", vo1.getCreateTime());
        InviteVO vo2 = result.getRows().get(1);
        assertEquals("年假怎么算", vo2.getQuestionTitle());
        assertEquals("王五", vo2.getInviterName());
        assertEquals("answered", vo2.getStatus());
        verify(questionRepository, times(1)).selectByIds(anyList());
        verify(userService, times(1)).selectListByIds(anyList());
    }

    @Test
    @DisplayName("myInvites 空页短路：不打问题/用户批量查询；userId 空拒绝")
    void myInvitesEmptyShortCircuit() {
        assertThrows(ServiceException.class, () -> service.myInvites(null, 1, 10));

        when(inviteRepository.pageByInvitee(INVITEE1, 1, 10))
                .thenReturn(PageResult.empty(1, 10));

        PageResult<InviteVO> result = service.myInvites(INVITEE1, 1, 10);

        assertTrue(result.getRows().isEmpty());
        verifyNoInteractions(questionRepository, userService);
    }
}
