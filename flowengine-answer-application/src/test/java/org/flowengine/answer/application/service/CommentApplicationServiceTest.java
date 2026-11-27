package org.flowengine.answer.application.service;

import org.flowengine.answer.application.dto.CommentPublishCmd;
import org.flowengine.answer.application.dto.CommentVO;
import org.flowengine.answer.application.support.NoticeSender;
import org.flowengine.answer.domain.common.PageResult;
import org.flowengine.answer.domain.entity.QaAnswer;
import org.flowengine.answer.domain.entity.QaComment;
import org.flowengine.answer.domain.entity.QaQuestion;
import org.flowengine.answer.domain.repository.AnswerRepository;
import org.flowengine.answer.domain.repository.CommentRepository;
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
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 评论应用服务测试（Task 8）。
 * 20261126-chenweihua：纯 Mockito 单测，mock 全部仓储端口与 UserService/NoticeSender，不触库不触容器。
 * 需求说明四类钉死：closed 禁评抛 / 自评论不发通知 verify never / replyToId 不存在抛 /
 * answer 目标所属问题 closed 也禁评 / deleteComment 陌生人抛；
 * pageComments 批量 authorName + replyTo 姓名各一次批量查询（禁 N+1），pageSize 上限 100。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@DisplayName("评论应用服务")
class CommentApplicationServiceTest {

    @Mock
    private CommentRepository commentRepository;
    @Mock
    private QuestionRepository questionRepository;
    @Mock
    private AnswerRepository answerRepository;
    @Mock
    private UserService userService;
    @Mock
    private NoticeSender noticeSender;

    private CommentApplicationService service;

    private static final Long QID = 501L;
    private static final Long AID = 601L;
    private static final Long CID = 701L;
    private static final Long REPLY_CID = 700L;
    private static final Long ASKER = 9L;
    private static final Long ANSWERER = 8L;
    private static final Long COMMENTER = 7L;

    @BeforeEach
    void setUp() {
        service = new CommentApplicationService(commentRepository, questionRepository,
                answerRepository, userService, noticeSender);
    }

    // ==================== 夹具 ====================

    private static QaQuestion question() {
        QaQuestion q = new QaQuestion();
        q.setId(QID);
        q.setTitle("如何报销差旅费");
        q.setAuthorId(ASKER);
        q.setStatus("open");
        return q;
    }

    private static QaAnswer answer() {
        QaAnswer a = new QaAnswer();
        a.setId(AID);
        a.setQuestionId(QID);
        a.setAuthorId(ANSWERER);
        return a;
    }

    private static QaComment comment(Long id, Long authorId, Long replyToId) {
        QaComment c = new QaComment();
        c.setId(id);
        c.setTargetType("question");
        c.setTargetId(QID);
        c.setContent("追问内容");
        c.setAuthorId(authorId);
        c.setReplyToId(replyToId);
        c.setCreateTime(LocalDateTime.of(2026, 11, 26, 12, 0, 0));
        return c;
    }

    private static CommentPublishCmd cmd(String targetType, String targetId) {
        CommentPublishCmd cmd = new CommentPublishCmd();
        cmd.setTargetType(targetType);
        cmd.setTargetId(targetId);
        cmd.setContent("  请问发票丢了怎么办  ");
        return cmd;
    }

    private static UserDTO user(Long id, String nickName) {
        UserDTO u = new UserDTO();
        u.setUserId(id);
        u.setNickName(nickName);
        return u;
    }

    private void stubCommentInsertBackfill() {
        doAnswer(inv -> {
            QaComment c = inv.getArgument(0);
            c.setId(CID);
            return 1;
        }).when(commentRepository).insert(any(QaComment.class));
    }

    // ==================== publishComment ====================

    @Test
    @DisplayName("publishComment 问题评论成功：内容 trim 落库 + 通知提问者（afterCommit 走 NoticeSender）")
    void publishQuestionCommentSuccessNotifiesAuthor() {
        when(questionRepository.selectById(QID)).thenReturn(question());
        stubCommentInsertBackfill();

        Long id = service.publishComment(cmd("question", "501"), COMMENTER, "李四");

        assertEquals(CID, id);
        ArgumentCaptor<QaComment> captor = ArgumentCaptor.forClass(QaComment.class);
        verify(commentRepository).insert(captor.capture());
        QaComment saved = captor.getValue();
        assertEquals("question", saved.getTargetType());
        assertEquals(QID, saved.getTargetId());
        assertEquals("请问发票丢了怎么办", saved.getContent());
        assertEquals(COMMENTER, saved.getAuthorId());
        assertEquals("0", saved.getDelFlag());
        assertEquals(COMMENTER, saved.getCreateBy());
        assertNotNull(saved.getCreateTime());
        assertNull(saved.getReplyToId());
        verify(noticeSender).sendQuestionNotice(anyString(), eq(ASKER), eq(COMMENTER), eq(QID));
    }

    @Test
    @DisplayName("publishComment closed 问题禁评：抛 ServiceException，零落库零通知（brief）")
    void publishClosedQuestionRejected() {
        QaQuestion closed = question();
        closed.setStatus("closed");
        when(questionRepository.selectById(QID)).thenReturn(closed);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.publishComment(cmd("question", "501"), COMMENTER, "李四"));
        assertEquals("问题已关闭，禁止评论", ex.getMessage());
        verify(commentRepository, never()).insert(any(QaComment.class));
        verifyNoInteractions(noticeSender);
    }

    @Test
    @DisplayName("publishComment answer 目标所属问题 closed 也禁评（补充边界）")
    void publishAnswerUnderClosedQuestionRejected() {
        when(answerRepository.selectById(AID)).thenReturn(answer());
        QaQuestion closed = question();
        closed.setStatus("closed");
        when(questionRepository.selectById(QID)).thenReturn(closed);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.publishComment(cmd("answer", "601"), COMMENTER, "李四"));
        assertEquals("问题已关闭，禁止评论", ex.getMessage());
        verify(commentRepository, never()).insert(any(QaComment.class));
        verifyNoInteractions(noticeSender);
    }

    @Test
    @DisplayName("publishComment 自评论不发通知：落库成功，verify NoticeSender never（brief）")
    void publishSelfCommentNoNotice() {
        when(questionRepository.selectById(QID)).thenReturn(question());
        stubCommentInsertBackfill();

        service.publishComment(cmd("question", "501"), ASKER, "张三");

        verify(commentRepository).insert(any(QaComment.class));
        verifyNoInteractions(noticeSender);
    }

    @Test
    @DisplayName("publishComment 回答评论：通知回答作者，contentUrl 锚定所属问题 qid")
    void publishAnswerCommentNotifiesAnswerAuthor() {
        when(answerRepository.selectById(AID)).thenReturn(answer());
        when(questionRepository.selectById(QID)).thenReturn(question());
        stubCommentInsertBackfill();

        service.publishComment(cmd("answer", "601"), COMMENTER, "李四");

        ArgumentCaptor<QaComment> captor = ArgumentCaptor.forClass(QaComment.class);
        verify(commentRepository).insert(captor.capture());
        assertEquals("answer", captor.getValue().getTargetType());
        assertEquals(AID, captor.getValue().getTargetId());
        verify(noticeSender).sendQuestionNotice(anyString(), eq(ANSWERER), eq(COMMENTER), eq(QID));
    }

    @Test
    @DisplayName("publishComment targetType 白名单外拒绝；targetId 空/非法拒绝；均不打库")
    void publishInvalidTargetTypeOrIdRejected() {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.publishComment(cmd("user", "501"), COMMENTER, "李四"));
        assertEquals("评论目标类型不正确", ex.getMessage());

        assertThrows(ServiceException.class,
                () -> service.publishComment(cmd("question", "  "), COMMENTER, "李四"));
        assertThrows(ServiceException.class,
                () -> service.publishComment(cmd("question", "abc"), COMMENTER, "李四"));
        assertThrows(ServiceException.class,
                () -> service.publishComment(null, COMMENTER, "李四"));

        verifyNoInteractions(commentRepository, questionRepository, answerRepository, noticeSender);
    }

    @Test
    @DisplayName("publishComment content 空白/超 1000 拒绝；恰 1000 放行（边界）")
    void publishBlankOrTooLongContentRejected() {
        CommentPublishCmd blank = cmd("question", "501");
        blank.setContent("   ");
        assertThrows(ServiceException.class, () -> service.publishComment(blank, COMMENTER, "李四"));

        CommentPublishCmd tooLong = cmd("question", "501");
        tooLong.setContent("a".repeat(1001));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.publishComment(tooLong, COMMENTER, "李四"));
        assertEquals("评论内容不能超过1000字", ex.getMessage());
        verify(commentRepository, never()).insert(any(QaComment.class));

        when(questionRepository.selectById(QID)).thenReturn(question());
        stubCommentInsertBackfill();
        CommentPublishCmd exact = cmd("question", "501");
        exact.setContent("a".repeat(1000));
        service.publishComment(exact, COMMENTER, "李四");
        verify(commentRepository, times(1)).insert(any(QaComment.class));
    }

    @Test
    @DisplayName("publishComment 目标不存在拒绝：question null / answer null 均抛")
    void publishMissingTargetRejected() {
        when(questionRepository.selectById(QID)).thenReturn(null);
        assertThrows(ServiceException.class,
                () -> service.publishComment(cmd("question", "501"), COMMENTER, "李四"));

        when(answerRepository.selectById(AID)).thenReturn(null);
        assertThrows(ServiceException.class,
                () -> service.publishComment(cmd("answer", "601"), COMMENTER, "李四"));
        verify(commentRepository, never()).insert(any(QaComment.class));
    }

    @Test
    @DisplayName("publishComment replyToId 不存在抛（补充边界）；存在则透传落库")
    void publishReplyToExistenceChecked() {
        when(questionRepository.selectById(QID)).thenReturn(question());
        CommentPublishCmd missing = cmd("question", "501");
        missing.setReplyToId("999");
        when(commentRepository.selectById(999L)).thenReturn(null);
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.publishComment(missing, COMMENTER, "李四"));
        assertEquals("回复的评论不存在或已删除", ex.getMessage());
        verify(commentRepository, never()).insert(any(QaComment.class));

        when(commentRepository.selectById(REPLY_CID)).thenReturn(comment(REPLY_CID, ANSWERER, null));
        stubCommentInsertBackfill();
        CommentPublishCmd ok = cmd("question", "501");
        ok.setReplyToId(String.valueOf(REPLY_CID));
        service.publishComment(ok, COMMENTER, "李四");
        ArgumentCaptor<QaComment> captor = ArgumentCaptor.forClass(QaComment.class);
        verify(commentRepository).insert(captor.capture());
        assertEquals(REPLY_CID, captor.getValue().getReplyToId());
    }

    @Test
    @DisplayName("publishComment replyToId 跨目标拒绝：问题评论不能回复回答下的评论")
    void publishReplyToCrossTargetRejected() {
        when(questionRepository.selectById(QID)).thenReturn(question());
        QaComment answerComment = comment(REPLY_CID, ANSWERER, null);
        answerComment.setTargetType("answer");
        answerComment.setTargetId(AID);
        when(commentRepository.selectById(REPLY_CID)).thenReturn(answerComment);

        CommentPublishCmd cmd = cmd("question", "501");
        cmd.setReplyToId(String.valueOf(REPLY_CID));
        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.publishComment(cmd, COMMENTER, "李四"));
        assertEquals("只能回复同一目标下的评论", ex.getMessage());
        verify(commentRepository, never()).insert(any(QaComment.class));
    }

    // ==================== deleteComment ====================

    @Test
    @DisplayName("deleteComment 作者本人/管理员均可删；陌生人拒绝（补充边界）")
    void deleteCommentAuthorOrAdminOnly() {
        when(commentRepository.selectById(CID)).thenReturn(comment(CID, COMMENTER, null));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.deleteComment(CID, ASKER, false));
        assertEquals("仅评论作者或管理员可删除评论", ex.getMessage());
        verify(commentRepository, never()).softDeleteById(anyLong());

        service.deleteComment(CID, COMMENTER, false);
        service.deleteComment(CID, ASKER, true);
        verify(commentRepository, times(2)).softDeleteById(CID);
    }

    @Test
    @DisplayName("deleteComment 评论不存在/id 空拒绝")
    void deleteCommentMissingRejected() {
        assertThrows(ServiceException.class, () -> service.deleteComment(null, COMMENTER, true));
        when(commentRepository.selectById(CID)).thenReturn(null);
        assertThrows(ServiceException.class, () -> service.deleteComment(CID, COMMENTER, true));
        verify(commentRepository, never()).softDeleteById(anyLong());
    }

    // ==================== pageComments：批量组装禁 N+1 ====================

    @Test
    @DisplayName("pageComments 批量组装：authorName + replyToName 各一次批量查询，pageSize 上限 100")
    void pageCommentsAssemblesInBatch() {
        QaComment c1 = comment(CID, COMMENTER, null);
        QaComment c2 = comment(702L, ANSWERER, REPLY_CID);
        when(commentRepository.pageByTarget("question", QID, 1, 100))
                .thenReturn(PageResult.of(List.of(c1, c2), 2, 1, 100));
        when(commentRepository.selectByIds(List.of(REPLY_CID)))
                .thenReturn(List.of(comment(REPLY_CID, ASKER, null)));
        when(userService.selectListByIds(anyList())).thenReturn(
                List.of(user(COMMENTER, "李四"), user(ANSWERER, "王五"), user(ASKER, "张三")));

        PageResult<CommentVO> result = service.pageComments("question", QID, 1, 500);

        assertEquals(2, result.getRows().size());
        CommentVO vo1 = result.getRows().get(0);
        assertEquals("701", vo1.getId());
        assertEquals("question", vo1.getTargetType());
        assertEquals("501", vo1.getTargetId());
        assertEquals("追问内容", vo1.getContent());
        assertEquals("7", vo1.getAuthorId());
        assertEquals("李四", vo1.getAuthorName());
        assertNull(vo1.getReplyToId());
        assertNull(vo1.getReplyToName());
        assertEquals("2026-11-26 12:00:00", vo1.getCreateTime());
        CommentVO vo2 = result.getRows().get(1);
        assertEquals("700", vo2.getReplyToId());
        assertEquals("张三", vo2.getReplyToName());
        assertEquals("王五", vo2.getAuthorName());
        // 禁 N+1：被回复评论一次批量回查，姓名（作者+被回复作者）一次批量取
        verify(commentRepository, times(1)).selectByIds(anyList());
        verify(userService, times(1)).selectListByIds(anyList());
    }

    @Test
    @DisplayName("pageComments 无 replyTo 短路不打评论回查；targetType 白名单校验")
    void pageCommentsNoReplyShortCircuitAndWhitelist() {
        assertThrows(ServiceException.class, () -> service.pageComments("user", QID, 1, 10));
        assertThrows(ServiceException.class, () -> service.pageComments("question", null, 1, 10));

        when(commentRepository.pageByTarget("question", QID, 1, 10))
                .thenReturn(PageResult.of(List.of(comment(CID, COMMENTER, null)), 1, 1, 10));
        when(userService.selectListByIds(anyList())).thenReturn(List.of(user(COMMENTER, "李四")));

        PageResult<CommentVO> result = service.pageComments("question", QID, 1, 10);

        assertEquals("李四", result.getRows().get(0).getAuthorName());
        verify(commentRepository, never()).selectByIds(anyList());
    }
}
