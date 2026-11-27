package org.flowengine.answer.application.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowengine.answer.application.dto.AnswerPublishCmd;
import org.flowengine.answer.application.dto.AnswerVO;
import org.flowengine.answer.application.dto.AttachmentVO;
import org.flowengine.answer.application.support.NoticeSender;
import org.flowengine.answer.domain.common.PageResult;
import org.flowengine.answer.domain.entity.QaAnswer;
import org.flowengine.answer.domain.entity.QaLike;
import org.flowengine.answer.domain.entity.QaQuestion;
import org.flowengine.answer.domain.repository.AnswerRepository;
import org.flowengine.answer.domain.repository.CommentRepository;
import org.flowengine.answer.domain.repository.InviteRepository;
import org.flowengine.answer.domain.repository.LikeRepository;
import org.flowengine.answer.domain.repository.QuestionRepository;
import org.flowengine.common.core.domain.dto.UserDTO;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.service.UserService;
import org.flowengine.common.core.utils.SpringUtils;
import org.flowengine.community.application.community.service.PointsService;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.support.GenericApplicationContext;
import org.springframework.dao.DuplicateKeyException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 回答应用服务测试（Task 7）。
 * 20261126-chenweihua：纯 Mockito 单测，mock 全部仓储端口与跨域服务，不触库不触 Spring 容器。
 * 重点钉住采纳更换积分转移五类口径（需求说明 Step 1）：非作者抛 / 首次采纳 active 结算 /
 * 已结算更换双扣双发且不再 settleAnswer / 重复采纳零记账 / 无悬赏更换只转 10；
 * 补控制器裁决：closed 拒采纳、delete 级联软删回答评论、被采纳回答删除置空并扣回积分
 * （settled 双扣 10+悬赏且 bountyStatus 不变防双发；closed 保持 closed 不重开；resolved 无悬赏只扣 10 回 open）。
 * 所有积分调用 remark 必须带 qid/aid（流水可追溯），用例按逐字 remark 钉死。
 *
 * <p>JsonUtils 静态取 Spring 的 ObjectMapper——@BeforeAll 灌最小 BeanFactory，不起容器（同 T6）。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@DisplayName("回答应用服务")
class AnswerApplicationServiceTest {

    /** JsonUtils 静态初始化需要 Spring 环境取 ObjectMapper：灌最小上下文，不起完整容器 */
    @BeforeAll
    static void initJsonUtils() {
        GenericApplicationContext context = new GenericApplicationContext();
        context.getBeanFactory().registerSingleton("objectMapper", new ObjectMapper());
        context.refresh();
        new SpringUtils().setApplicationContext(context);
    }

    @Mock
    private QuestionRepository questionRepository;
    @Mock
    private AnswerRepository answerRepository;
    @Mock
    private CommentRepository commentRepository;
    @Mock
    private LikeRepository likeRepository;
    @Mock
    private InviteRepository inviteRepository;
    @Mock
    private PointsService pointsService;
    @Mock
    private UserService userService;
    @Mock
    private NoticeSender noticeSender;

    private AnswerApplicationService service;

    private static final Long QID = 501L;
    private static final Long AID = 601L;
    private static final Long OLD_AID = 600L;
    private static final Long ASKER = 9L;
    private static final Long NEW_ANSWERER = 8L;
    private static final Long OLD_ANSWERER = 6L;
    private static final Long VIEWER = 7L;

    @BeforeEach
    void setUp() {
        service = new AnswerApplicationService(questionRepository, answerRepository,
                commentRepository, likeRepository, inviteRepository, pointsService,
                userService, noticeSender);
        // 默认软删成功；delete 成功路径依赖行数守卫放行，禁用路径用 verify 断言未触达
        lenient().when(answerRepository.softDeleteById(anyLong())).thenReturn(1);
    }

    // ==================== 夹具 ====================

    private static QaQuestion question() {
        QaQuestion q = new QaQuestion();
        q.setId(QID);
        q.setTitle("如何报销差旅费");
        q.setAuthorId(ASKER);
        q.setStatus("open");
        q.setAnswerCount(2);
        q.setBountyStatus("none");
        q.setCreateTime(LocalDateTime.of(2026, 11, 26, 10, 30, 0));
        return q;
    }

    private static QaAnswer answer(Long id, Long authorId) {
        QaAnswer a = new QaAnswer();
        a.setId(id);
        a.setQuestionId(QID);
        a.setContent("<p>回答正文</p>");
        a.setAuthorId(authorId);
        a.setLikeCount(2);
        a.setIsAccepted("0");
        a.setCreateTime(LocalDateTime.of(2026, 11, 26, 11, 0, 0));
        return a;
    }

    private static UserDTO user(Long id, String nickName) {
        UserDTO u = new UserDTO();
        u.setUserId(id);
        u.setNickName(nickName);
        return u;
    }

    private static AnswerPublishCmd publishCmd() {
        AnswerPublishCmd cmd = new AnswerPublishCmd();
        cmd.setQuestionId(String.valueOf(QID));
        cmd.setContent("<p>你好&nbsp;世界</p>");
        return cmd;
    }

    private void stubAnswerInsertBackfill() {
        doAnswer(inv -> {
            QaAnswer a = inv.getArgument(0);
            a.setId(AID);
            return 1;
        }).when(answerRepository).insert(any(QaAnswer.class));
    }

    // ==================== accept：核心转移五类 + 裁决 ====================

    @Test
    @DisplayName("accept 非提问者：抛 ServiceException，零记账零落库")
    void acceptByNonAuthorThrows() {
        when(questionRepository.selectByIdForUpdate(QID)).thenReturn(question());

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.accept(QID, AID, VIEWER, "路人"));
        assertEquals("仅提问者可采纳答案", ex.getMessage());
        verifyNoInteractions(pointsService);
        verify(answerRepository, never()).markAccepted(anyLong());
        verify(questionRepository, never()).updateAccepted(any(QaQuestion.class));
    }

    @Test
    @DisplayName("accept closed 问题：先状态后权限，拒绝且零记账")
    void acceptClosedQuestionRejected() {
        QaQuestion q = question();
        q.setStatus("closed");
        when(questionRepository.selectByIdForUpdate(QID)).thenReturn(q);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.accept(QID, AID, ASKER, "张三"));
        assertEquals("问题已关闭，禁止采纳", ex.getMessage());
        verifyNoInteractions(pointsService);
        verify(answerRepository, never()).markAccepted(anyLong());
    }

    @Test
    @DisplayName("accept 问题不存在 / 回答不存在或不属于该问题：均拒绝")
    void acceptMissingQuestionOrAnswerRejected() {
        when(questionRepository.selectByIdForUpdate(QID)).thenReturn(null);
        assertThrows(ServiceException.class, () -> service.accept(QID, AID, ASKER, "张三"));

        when(questionRepository.selectByIdForUpdate(QID)).thenReturn(question());
        when(answerRepository.selectById(AID)).thenReturn(null);
        assertThrows(ServiceException.class, () -> service.accept(QID, AID, ASKER, "张三"));

        QaAnswer foreign = answer(AID, NEW_ANSWERER);
        foreign.setQuestionId(999L);
        when(answerRepository.selectById(AID)).thenReturn(foreign);
        assertThrows(ServiceException.class, () -> service.accept(QID, AID, ASKER, "张三"));
        verifyNoInteractions(pointsService);
    }

    @Test
    @DisplayName("accept 首次采纳 active 悬赏：QA_ACCEPTED +10 + settleAnswer + markBountySettled")
    void acceptFirstTimeActiveBountySettles() {
        QaQuestion q = question();
        q.setBountyStatus("active");
        q.setBountyPoints(30);
        when(questionRepository.selectByIdForUpdate(QID)).thenReturn(q);
        when(answerRepository.selectById(AID)).thenReturn(answer(AID, NEW_ANSWERER));
        when(userService.selectListByIds(anyList())).thenReturn(List.of(user(NEW_ANSWERER, "李四")));

        service.accept(QID, AID, ASKER, "张三");

        verify(pointsService, never()).revokeSettle(anyLong(), anyString(), anyLong(), anyInt(), anyString());
        verify(answerRepository).clearAccepted(QID);
        verify(answerRepository).markAccepted(AID);
        verify(pointsService).grantReward(NEW_ANSWERER, "李四", "QA_ACCEPTED", AID, 10,
                "回答被采纳 qid=" + QID + " aid=" + AID);
        verify(pointsService).settleAnswer(ASKER, NEW_ANSWERER, QID, AID, 30, "张三", "李四");
        ArgumentCaptor<QaQuestion> captor = ArgumentCaptor.forClass(QaQuestion.class);
        verify(questionRepository).updateAccepted(captor.capture());
        assertEquals(AID, captor.getValue().getAcceptedAnswerId());
        assertEquals("resolved", captor.getValue().getStatus());
        assertEquals("settled", captor.getValue().getBountyStatus());
        verify(noticeSender).sendQuestionNotice(anyString(), eq(NEW_ANSWERER), eq(ASKER), eq(QID));
    }

    @Test
    @DisplayName("accept 已结算更换：旧作者双扣(10+悬赏)、新作者双发(10+悬赏)，不再 settleAnswer")
    void acceptSwitchSettledDoubleRevokeDoubleGrant() {
        QaQuestion q = question();
        q.setStatus("resolved");
        q.setBountyStatus("settled");
        q.setBountyPoints(30);
        q.setAcceptedAnswerId(OLD_AID);
        when(questionRepository.selectByIdForUpdate(QID)).thenReturn(q);
        when(answerRepository.selectById(AID)).thenReturn(answer(AID, NEW_ANSWERER));
        when(answerRepository.selectById(OLD_AID)).thenReturn(answer(OLD_AID, OLD_ANSWERER));
        when(userService.selectListByIds(anyList()))
                .thenReturn(List.of(user(OLD_ANSWERER, "王五"), user(NEW_ANSWERER, "李四")));

        service.accept(QID, AID, ASKER, "张三");

        verify(pointsService).revokeSettle(OLD_ANSWERER, "王五", OLD_AID, 10,
                "采纳更换扣回采纳奖励 qid=" + QID + " aid=" + OLD_AID);
        verify(pointsService).revokeSettle(OLD_ANSWERER, "王五", QID, 30,
                "采纳更换扣回悬赏 qid=" + QID + " aid=" + OLD_AID);
        verify(pointsService).grantReward(NEW_ANSWERER, "李四", "QA_ACCEPTED", AID, 10,
                "回答被采纳 qid=" + QID + " aid=" + AID);
        verify(pointsService).grantReward(NEW_ANSWERER, "李四", "QA_BOUNTY", AID, 30,
                "采纳更换悬赏转移 qid=" + QID + " aid=" + AID);
        verify(pointsService, never()).settleAnswer(anyLong(), anyLong(), anyLong(), anyLong(),
                anyInt(), anyString(), anyString());
        // 先清旧再立新，顺序钉死
        InOrder order = inOrder(answerRepository);
        order.verify(answerRepository).clearAccepted(QID);
        order.verify(answerRepository).markAccepted(AID);
        ArgumentCaptor<QaQuestion> captor = ArgumentCaptor.forClass(QaQuestion.class);
        verify(questionRepository).updateAccepted(captor.capture());
        assertEquals(AID, captor.getValue().getAcceptedAnswerId());
        assertEquals("settled", captor.getValue().getBountyStatus());
    }

    @Test
    @DisplayName("accept 重复采纳同 aid：幂等直返，零记账零落库")
    void acceptSameAidIdempotentZeroAccounting() {
        QaQuestion q = question();
        q.setStatus("resolved");
        q.setAcceptedAnswerId(AID);
        when(questionRepository.selectByIdForUpdate(QID)).thenReturn(q);

        service.accept(QID, AID, ASKER, "张三");

        verifyNoInteractions(pointsService, answerRepository);
        verify(questionRepository, never()).updateAccepted(any(QaQuestion.class));
        verifyNoInteractions(noticeSender);
    }

    @Test
    @DisplayName("accept 无悬赏更换：只转 10 分（扣旧 10 + 发新 10），不动悬赏")
    void acceptSwitchNoBountyOnlyTen() {
        QaQuestion q = question();
        q.setStatus("resolved");
        q.setAcceptedAnswerId(OLD_AID);
        when(questionRepository.selectByIdForUpdate(QID)).thenReturn(q);
        when(answerRepository.selectById(AID)).thenReturn(answer(AID, NEW_ANSWERER));
        when(answerRepository.selectById(OLD_AID)).thenReturn(answer(OLD_AID, OLD_ANSWERER));
        when(userService.selectListByIds(anyList()))
                .thenReturn(List.of(user(OLD_ANSWERER, "王五"), user(NEW_ANSWERER, "李四")));

        service.accept(QID, AID, ASKER, "张三");

        verify(pointsService, times(1)).revokeSettle(OLD_ANSWERER, "王五", OLD_AID, 10,
                "采纳更换扣回采纳奖励 qid=" + QID + " aid=" + OLD_AID);
        verify(pointsService, times(1)).grantReward(NEW_ANSWERER, "李四", "QA_ACCEPTED", AID, 10,
                "回答被采纳 qid=" + QID + " aid=" + AID);
        verify(pointsService, times(1)).revokeSettle(anyLong(), anyString(), anyLong(), anyInt(), anyString());
        verify(pointsService, times(1)).grantReward(anyLong(), anyString(), anyString(), anyLong(), anyInt(), anyString());
        verify(pointsService, never()).settleAnswer(anyLong(), anyLong(), anyLong(), anyLong(),
                anyInt(), anyString(), anyString());
    }

    // ==================== publish ====================

    @Test
    @DisplayName("publish 成功：insert + incrAnswerCount(+1) + QA_ANSWER +5 + markAnswered + 通知提问者")
    void publishSuccessGrantsAndNotifies() {
        when(questionRepository.selectById(QID)).thenReturn(question());
        stubAnswerInsertBackfill();

        Long id = service.publish(publishCmd(), NEW_ANSWERER, "李四");

        assertEquals(AID, id);
        ArgumentCaptor<QaAnswer> captor = ArgumentCaptor.forClass(QaAnswer.class);
        verify(answerRepository).insert(captor.capture());
        assertEquals(QID, captor.getValue().getQuestionId());
        assertEquals(NEW_ANSWERER, captor.getValue().getAuthorId());
        assertEquals("你好 世界", captor.getValue().getContentText());
        assertEquals("0", captor.getValue().getIsAccepted());
        verify(questionRepository).incrAnswerCount(QID, 1);
        verify(pointsService).grantReward(NEW_ANSWERER, "李四", "QA_ANSWER", AID, 5,
                "发布回答 qid=" + QID + " aid=" + AID);
        verify(inviteRepository).markAnswered(QID, NEW_ANSWERER);
        verify(noticeSender).sendQuestionNotice(anyString(), eq(ASKER), eq(NEW_ANSWERER), eq(QID));
    }

    @Test
    @DisplayName("publish 入库前清洗富文本：script/onclick 被移除，正文保留")
    void publishSanitizesContentBeforePersist() {
        when(questionRepository.selectById(QID)).thenReturn(question());
        stubAnswerInsertBackfill();
        AnswerPublishCmd cmd = publishCmd();
        cmd.setContent("<p onclick=\"alert(1)\">正常正文<script>alert(2)</script></p>");

        service.publish(cmd, NEW_ANSWERER, "李四");

        ArgumentCaptor<QaAnswer> captor = ArgumentCaptor.forClass(QaAnswer.class);
        verify(answerRepository).insert(captor.capture());
        String saved = captor.getValue().getContent();
        assertFalse(saved.contains("<script"), "script 标签必须被清洗");
        assertFalse(saved.contains("onclick"), "事件属性必须被清洗");
        assertTrue(saved.contains("正常正文"), "正常文本必须保留");
    }

    @Test
    @DisplayName("publish 并发双写撞唯一索引：转业务提示，不记积分不发通知")
    void publishDuplicateKeyRaceRejected() {
        when(questionRepository.selectById(QID)).thenReturn(question());
        doThrow(new DuplicateKeyException("uq_qa_answer_author"))
                .when(answerRepository).insert(any(QaAnswer.class));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.publish(publishCmd(), NEW_ANSWERER, "李四"));

        assertEquals("你已回答过该问题，请编辑原回答", ex.getMessage());
        verifyNoInteractions(pointsService, noticeSender);
    }

    @Test
    @DisplayName("publish 同题同作者已有回答：拒绝重复发布，零落库零积分")
    void publishDuplicateAnswerRejected() {
        when(questionRepository.selectById(QID)).thenReturn(question());
        when(answerRepository.countByQuestionAndAuthor(QID, NEW_ANSWERER)).thenReturn(1L);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.publish(publishCmd(), NEW_ANSWERER, "李四"));

        assertEquals("你已回答过该问题，请编辑原回答", ex.getMessage());
        verify(answerRepository, never()).insert(any(QaAnswer.class));
        verifyNoInteractions(pointsService, noticeSender);
    }

    @Test
    @DisplayName("publish closed 问题拒绝；questionId 空/非法拒绝；均不落库")
    void publishClosedOrInvalidQuestionRejected() {
        QaQuestion closed = question();
        closed.setStatus("closed");
        when(questionRepository.selectById(QID)).thenReturn(closed);
        assertThrows(ServiceException.class, () -> service.publish(publishCmd(), NEW_ANSWERER, "李四"));

        AnswerPublishCmd blank = publishCmd();
        blank.setQuestionId("  ");
        assertThrows(ServiceException.class, () -> service.publish(blank, NEW_ANSWERER, "李四"));

        AnswerPublishCmd invalid = publishCmd();
        invalid.setQuestionId("abc");
        assertThrows(ServiceException.class, () -> service.publish(invalid, NEW_ANSWERER, "李四"));

        verify(answerRepository, never()).insert(any(QaAnswer.class));
        verifyNoInteractions(pointsService);
    }

    @Test
    @DisplayName("publish 正文超长拒绝（50000 上限），不落库不记积分")
    void publishRejectsOversizeContent() {
        when(questionRepository.selectById(QID)).thenReturn(question());
        AnswerPublishCmd huge = publishCmd();
        huge.setContent("字".repeat(50001));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.publish(huge, NEW_ANSWERER, "李四"));
        assertEquals("回答正文不能超过50000字", ex.getMessage());
        verify(answerRepository, never()).insert(any(QaAnswer.class));
        verifyNoInteractions(pointsService);
    }

    @Test
    @DisplayName("publish 自答自问：不发通知（自己不收自己的回答通知）")
    void publishSelfAnswerNoNotice() {
        when(questionRepository.selectById(QID)).thenReturn(question());
        stubAnswerInsertBackfill();

        service.publish(publishCmd(), ASKER, "张三");

        verifyNoInteractions(noticeSender);
        verify(pointsService).grantReward(ASKER, "张三", "QA_ANSWER", AID, 5,
                "发布回答 qid=" + QID + " aid=" + AID);
    }

    // ==================== delete：级联评论 + 被采纳置空扣回 + closed 守卫 ====================

    @Test
    @DisplayName("delete 普通回答：级联软删评论 + incrAnswerCount(-1)，不动采纳列")
    void deleteCascadesCommentsAndDecrements() {
        when(answerRepository.selectById(AID)).thenReturn(answer(AID, NEW_ANSWERER));

        service.delete(AID, NEW_ANSWERER);

        verify(commentRepository).softDeleteByTarget("answer", AID);
        verify(answerRepository).softDeleteById(AID);
        verify(questionRepository).incrAnswerCount(QID, -1);
        verify(questionRepository, never()).updateAccepted(any(QaQuestion.class));
        verifyNoInteractions(pointsService);
    }

    @Test
    @DisplayName("delete settled 被采纳回答：双扣(10+悬赏)、bountyStatus 保持 settled、status 回 open")
    void deleteAcceptedSettledRevokesBountyAndReward() {
        QaAnswer accepted = answer(AID, NEW_ANSWERER);
        accepted.setIsAccepted("1");
        when(answerRepository.selectById(AID)).thenReturn(accepted);
        QaQuestion q = question();
        q.setStatus("resolved");
        q.setBountyStatus("settled");
        q.setBountyPoints(30);
        q.setAcceptedAnswerId(AID);
        when(questionRepository.selectById(QID)).thenReturn(q);
        when(userService.selectListByIds(anyList())).thenReturn(List.of(user(NEW_ANSWERER, "李四")));

        service.delete(AID, NEW_ANSWERER);

        // 裁决B：作者自删被采纳回答时扣回，防双发——再采纳他人时 settled 直发分支净发放恰一次
        verify(pointsService).revokeSettle(NEW_ANSWERER, "李四", QID, 30,
                "删除被采纳回答扣回悬赏 qid=" + QID + " aid=" + AID);
        verify(pointsService).revokeSettle(NEW_ANSWERER, "李四", AID, 10,
                "删除被采纳回答扣回采纳奖励 qid=" + QID + " aid=" + AID);
        verify(pointsService, times(2)).revokeSettle(anyLong(), anyString(), anyLong(), anyInt(), anyString());
        verify(pointsService, never()).grantReward(anyLong(), anyString(), anyString(), anyLong(), anyInt(), anyString());
        ArgumentCaptor<QaQuestion> captor = ArgumentCaptor.forClass(QaQuestion.class);
        verify(questionRepository).updateAccepted(captor.capture());
        assertNull(captor.getValue().getAcceptedAnswerId());
        assertEquals("open", captor.getValue().getStatus());
        assertEquals("settled", captor.getValue().getBountyStatus());
        verify(commentRepository).softDeleteByTarget("answer", AID);
        verify(questionRepository).incrAnswerCount(QID, -1);
    }

    @Test
    @DisplayName("delete closed 问题的被采纳回答：只清 acceptedAnswerId，closed 保持 closed 不重开")
    void deleteAcceptedClosedQuestionStaysClosed() {
        QaAnswer accepted = answer(AID, NEW_ANSWERER);
        accepted.setIsAccepted("1");
        when(answerRepository.selectById(AID)).thenReturn(accepted);
        QaQuestion q = question();
        q.setStatus("closed");
        q.setAcceptedAnswerId(AID);
        when(questionRepository.selectById(QID)).thenReturn(q);
        when(userService.selectListByIds(anyList())).thenReturn(List.of(user(NEW_ANSWERER, "李四")));

        service.delete(AID, NEW_ANSWERER);

        // 裁决A：closed 是提问者主动终态，删回答只清采纳列，不得重开
        ArgumentCaptor<QaQuestion> captor = ArgumentCaptor.forClass(QaQuestion.class);
        verify(questionRepository).updateAccepted(captor.capture());
        assertNull(captor.getValue().getAcceptedAnswerId());
        assertEquals("closed", captor.getValue().getStatus());
        // 裁决B 与悬赏状态无关：当前被采纳回答被删，采纳奖励 10 照扣
        verify(pointsService, times(1)).revokeSettle(NEW_ANSWERER, "李四", AID, 10,
                "删除被采纳回答扣回采纳奖励 qid=" + QID + " aid=" + AID);
    }

    @Test
    @DisplayName("delete resolved 无悬赏被采纳回答：只扣 10 采纳奖励，status 回 open")
    void deleteAcceptedResolvedNoBountyOnlyTenRevoke() {
        QaAnswer accepted = answer(AID, NEW_ANSWERER);
        accepted.setIsAccepted("1");
        when(answerRepository.selectById(AID)).thenReturn(accepted);
        QaQuestion q = question();
        q.setStatus("resolved");
        q.setAcceptedAnswerId(AID);
        when(questionRepository.selectById(QID)).thenReturn(q);
        when(userService.selectListByIds(anyList())).thenReturn(List.of(user(NEW_ANSWERER, "李四")));

        service.delete(AID, NEW_ANSWERER);

        verify(pointsService, times(1)).revokeSettle(NEW_ANSWERER, "李四", AID, 10,
                "删除被采纳回答扣回采纳奖励 qid=" + QID + " aid=" + AID);
        verify(pointsService, times(1)).revokeSettle(anyLong(), anyString(), anyLong(), anyInt(), anyString());
        ArgumentCaptor<QaQuestion> captor = ArgumentCaptor.forClass(QaQuestion.class);
        verify(questionRepository).updateAccepted(captor.capture());
        assertNull(captor.getValue().getAcceptedAnswerId());
        assertEquals("open", captor.getValue().getStatus());
        assertEquals("none", captor.getValue().getBountyStatus());
    }

    @Test
    @DisplayName("delete 非作者：拒绝且不动任何表")
    void deleteForbiddenForNonAuthor() {
        when(answerRepository.selectById(AID)).thenReturn(answer(AID, NEW_ANSWERER));

        assertThrows(ServiceException.class, () -> service.delete(AID, VIEWER));
        verify(answerRepository, never()).softDeleteById(anyLong());
        verify(commentRepository, never()).softDeleteByTarget(anyString(), anyLong());
        verify(questionRepository, never()).incrAnswerCount(anyLong(), anyInt());
    }

    // ==================== update ====================

    @Test
    @DisplayName("update 仅作者：去标签纯文本 + updateContent；非作者拒绝")
    void updateAuthorOnlyAndStripsHtml() {
        QaAnswer editable = answer(AID, NEW_ANSWERER);
        editable.setQuestionId(QID);
        when(answerRepository.selectById(AID)).thenReturn(editable);
        when(questionRepository.selectById(QID)).thenReturn(question());
        AnswerPublishCmd cmd = new AnswerPublishCmd();
        cmd.setContent("<p>改后&nbsp;正文</p>");

        service.update(AID, cmd, NEW_ANSWERER);

        ArgumentCaptor<QaAnswer> captor = ArgumentCaptor.forClass(QaAnswer.class);
        verify(answerRepository).updateContent(captor.capture());
        assertEquals("改后 正文", captor.getValue().getContentText());
        assertEquals(NEW_ANSWERER, captor.getValue().getUpdateBy());
        // 清空附件后必须写 '[]' 而非 NULL：列 NOT NULL DEFAULT '[]'，显式 NULL 会 500
        assertEquals("[]", captor.getValue().getAttachments());

        assertThrows(ServiceException.class, () -> service.update(AID, cmd, VIEWER));
        verify(answerRepository, times(1)).updateContent(any(QaAnswer.class));
    }

    @Test
    @DisplayName("update closed 问题下的回答：终态冻结，拒绝且不落库")
    void updateRejectedWhenQuestionClosed() {
        QaAnswer a = answer(AID, NEW_ANSWERER);
        a.setQuestionId(QID);
        when(answerRepository.selectById(AID)).thenReturn(a);
        QaQuestion closed = question();
        closed.setStatus("closed");
        when(questionRepository.selectById(QID)).thenReturn(closed);
        AnswerPublishCmd cmd = new AnswerPublishCmd();
        cmd.setContent("<p>还想改</p>");

        ServiceException ex = assertThrows(ServiceException.class, () -> service.update(AID, cmd, NEW_ANSWERER));
        assertEquals("问题已关闭，禁止编辑回答", ex.getMessage());
        verify(answerRepository, never()).updateContent(any(QaAnswer.class));
    }

    // ==================== like / unlike 幂等（不计积分） ====================

    @Test
    @DisplayName("like 首赞 +1 仅一次，已赞再赞幂等；不计积分")
    void likeIdempotentNoPoints() {
        when(answerRepository.selectById(AID)).thenReturn(answer(AID, NEW_ANSWERER));
        // ON CONFLICT DO NOTHING：首插成功=true，再点=false（已赞）
        when(likeRepository.insertIfAbsent(any(QaLike.class))).thenReturn(true, false);

        service.like(AID, VIEWER);
        service.like(AID, VIEWER);

        verify(likeRepository, times(2)).insertIfAbsent(any(QaLike.class));
        verify(answerRepository, times(1)).incrLikeCount(AID, 1);
        verifyNoInteractions(pointsService);
    }

    @Test
    @DisplayName("unlike 已赞 -1 仅一次，未赞直接返回")
    void unlikeIdempotent() {
        when(answerRepository.selectById(AID)).thenReturn(answer(AID, NEW_ANSWERER));
        // 条件更新影响 1 行=本次取消成功，0 行=未赞/已被并发取消
        when(likeRepository.softDelete(VIEWER, "answer", AID)).thenReturn(1, 0);

        service.unlike(AID, VIEWER);
        service.unlike(AID, VIEWER);

        verify(likeRepository, times(2)).softDelete(VIEWER, "answer", AID);
        verify(answerRepository, times(1)).incrLikeCount(AID, -1);
        verify(answerRepository, never()).incrLikeCount(AID, 1);
    }

    // ==================== pageByQuestion：批量组装禁 N+1 ====================

    @Test
    @DisplayName("pageByQuestion 批量组装：姓名/赞各一次批量查询，isAccepted/附件/时间映射，pageSize 上限 100")
    void pageByQuestionAssemblesInBatch() {
        QaAnswer a1 = answer(AID, NEW_ANSWERER);
        a1.setIsAccepted("1");
        a1.setAttachments("[{\"id\":\"1\",\"fileName\":\"a.pdf\",\"fileHref\":\"/profile/a.pdf\"}]");
        QaAnswer a2 = answer(602L, OLD_ANSWERER);
        when(answerRepository.pageByQuestion(QID, 1, 100))
                .thenReturn(PageResult.of(List.of(a1, a2), 2, 1, 100));
        when(userService.selectListByIds(anyList()))
                .thenReturn(List.of(user(NEW_ANSWERER, "李四"), user(OLD_ANSWERER, "王五")));
        when(likeRepository.selectLikedTargetIds(eq(VIEWER), eq("answer"), anyList()))
                .thenReturn(Set.of(AID));

        PageResult<AnswerVO> result = service.pageByQuestion(QID, 1, 500, VIEWER);

        assertEquals(2, result.getRows().size());
        AnswerVO vo1 = result.getRows().get(0);
        assertEquals("601", vo1.getId());
        assertEquals("501", vo1.getQuestionId());
        assertEquals("8", vo1.getAuthorId());
        assertEquals("李四", vo1.getAuthorName());
        assertEquals(2, vo1.getLikeCount());
        assertTrue(vo1.getIsAccepted());
        assertTrue(vo1.getIsLiked());
        assertEquals(1, vo1.getAttachments().size());
        AttachmentVO att = vo1.getAttachments().get(0);
        assertEquals("a.pdf", att.getFileName());
        assertEquals("/profile/a.pdf", att.getFileHref());
        assertEquals("2026-11-26 11:00:00", vo1.getCreateTime());
        AnswerVO vo2 = result.getRows().get(1);
        assertEquals("王五", vo2.getAuthorName());
        assertFalse(vo2.getIsAccepted());
        assertFalse(vo2.getIsLiked());
        verify(userService, times(1)).selectListByIds(anyList());
        verify(likeRepository, times(1)).selectLikedTargetIds(eq(VIEWER), eq("answer"), anyList());
    }

    @Test
    @DisplayName("pageByQuestion 未登录视角：isLiked 恒 false，不打点赞表")
    void pageByQuestionAnonymousNoLikeQuery() {
        when(answerRepository.pageByQuestion(QID, 1, 10))
                .thenReturn(PageResult.of(List.of(answer(AID, NEW_ANSWERER)), 1, 1, 10));
        when(userService.selectListByIds(anyList())).thenReturn(List.of(user(NEW_ANSWERER, "李四")));

        PageResult<AnswerVO> result = service.pageByQuestion(QID, 1, 10, null);

        assertFalse(result.getRows().get(0).getIsLiked());
        verify(likeRepository, never()).selectLikedTargetIds(anyLong(), anyString(), anyList());
    }

    // ==================== myAnswers（Task 10 补：T6 需求说明划给 T7、T7 遗漏，此处闭环） ====================

    @Test
    @DisplayName("myAnswers 批量组装：问题标题一次 selectByIds、姓名/赞各一次批量查询，questionTitle 映射")
    void myAnswersAssemblesInBatch() {
        QaAnswer a1 = answer(AID, NEW_ANSWERER);
        QaAnswer a2 = answer(602L, NEW_ANSWERER);
        a2.setQuestionId(502L);
        when(answerRepository.pageByAuthor(NEW_ANSWERER, 1, 10))
                .thenReturn(PageResult.of(List.of(a1, a2), 2, 1, 10));
        QaQuestion q2 = question();
        q2.setId(502L);
        q2.setTitle("年假如何计算");
        when(questionRepository.selectByIds(anyList())).thenReturn(List.of(question(), q2));
        when(userService.selectListByIds(anyList())).thenReturn(List.of(user(NEW_ANSWERER, "李四")));
        when(likeRepository.selectLikedTargetIds(eq(NEW_ANSWERER), eq("answer"), anyList()))
                .thenReturn(Set.of(AID));

        PageResult<AnswerVO> result = service.myAnswers(NEW_ANSWERER, 1, 10);

        assertEquals(2, result.getRows().size());
        assertEquals("如何报销差旅费", result.getRows().get(0).getQuestionTitle());
        assertEquals("年假如何计算", result.getRows().get(1).getQuestionTitle());
        assertEquals("李四", result.getRows().get(0).getAuthorName());
        assertTrue(result.getRows().get(0).getIsLiked());
        assertFalse(result.getRows().get(1).getIsLiked());
        verify(questionRepository, times(1)).selectByIds(anyList());
        verify(userService, times(1)).selectListByIds(anyList());
        verify(likeRepository, times(1)).selectLikedTargetIds(eq(NEW_ANSWERER), eq("answer"), anyList());
    }

    @Test
    @DisplayName("myAnswers 问题已删标题留空；空页短路零回查；userId null 抛")
    void myAnswersDeletedTitleEmptyPageAndNullUser() {
        QaAnswer a1 = answer(AID, NEW_ANSWERER);
        when(answerRepository.pageByAuthor(NEW_ANSWERER, 1, 10))
                .thenReturn(PageResult.of(List.of(a1), 1, 1, 10));
        when(questionRepository.selectByIds(anyList())).thenReturn(List.of());
        when(userService.selectListByIds(anyList())).thenReturn(List.of(user(NEW_ANSWERER, "李四")));
        when(likeRepository.selectLikedTargetIds(eq(NEW_ANSWERER), eq("answer"), anyList()))
                .thenReturn(Set.of());

        PageResult<AnswerVO> result = service.myAnswers(NEW_ANSWERER, 1, 10);
        assertNull(result.getRows().get(0).getQuestionTitle(), "问题已软删，标题留空但回答如实展示");

        when(answerRepository.pageByAuthor(NEW_ANSWERER, 2, 10)).thenReturn(PageResult.empty(2, 10));
        assertTrue(service.myAnswers(NEW_ANSWERER, 2, 10).getRows().isEmpty());
        verify(questionRepository, times(1)).selectByIds(anyList());

        assertThrows(ServiceException.class, () -> service.myAnswers(null, 1, 10));
    }
}
