package org.flowengine.answer.application.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowengine.answer.application.dto.AttachmentVO;
import org.flowengine.answer.application.dto.QuestionDetailVO;
import org.flowengine.answer.application.dto.QuestionPublishCmd;
import org.flowengine.answer.application.dto.QuestionQuery;
import org.flowengine.answer.application.dto.QuestionUpdateCmd;
import org.flowengine.answer.application.dto.QuestionVO;
import org.flowengine.answer.application.support.AnswerAssembler;
import org.flowengine.answer.domain.common.PageResult;
import org.flowengine.answer.domain.entity.QaAnswer;
import org.flowengine.answer.domain.entity.QaCategory;
import org.flowengine.answer.domain.entity.QaCollect;
import org.flowengine.answer.domain.entity.QaQuestion;
import org.flowengine.answer.domain.entity.QaQuestionTag;
import org.flowengine.answer.domain.entity.QaTag;
import org.flowengine.answer.domain.repository.AnswerRepository;
import org.flowengine.answer.domain.repository.CategoryRepository;
import org.flowengine.answer.domain.repository.CollectRepository;
import org.flowengine.answer.domain.repository.CommentRepository;
import org.flowengine.answer.domain.repository.InviteRepository;
import org.flowengine.answer.domain.repository.LikeRepository;
import org.flowengine.answer.domain.repository.QuestionRepository;
import org.flowengine.answer.domain.repository.QuestionTagRepository;
import org.flowengine.answer.domain.repository.TagRepository;
import org.flowengine.common.core.domain.dto.UserDTO;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.service.UserService;
import org.flowengine.common.core.utils.SpringUtils;
import org.flowengine.community.application.community.dto.PointsAccountVO;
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

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 提问应用服务测试（Task 6）。
 * 20261126-chenweihua：纯 Mockito 单测，mock 全部仓储端口与跨域服务，不触库不触 Spring 容器。
 * 重点钉住四类口径：publish 积分不足不落库（verify insert never）、like/collect 幂等、
 * close 带 active 悬赏走 refundIfActive 守卫退还、delete 七表级联软删逐一对账。
 *
 * <p>两个测试期装配说明：
 * ① PointsService 是具体类且字段引用 community Mapper 类型，community-api 对其实现模块声明
 * optional 不传递——pom 以 test scope 补 flowengine-community-application 供 Mockito 织入；
 * ② common-json JsonUtils 静态取 Spring 的 ObjectMapper——@BeforeAll 给 SpringUtils
 * 灌一个只含 ObjectMapper 的最小 BeanFactory，不起容器。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@DisplayName("提问应用服务")
class QuestionApplicationServiceTest {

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
    private QuestionTagRepository questionTagRepository;
    @Mock
    private TagRepository tagRepository;
    @Mock
    private LikeRepository likeRepository;
    @Mock
    private CollectRepository collectRepository;
    @Mock
    private InviteRepository inviteRepository;
    @Mock
    private CategoryRepository categoryRepository;
    @Mock
    private PointsService pointsService;
    @Mock
    private UserService userService;

    private QuestionApplicationService service;

    private static final Long QID = 501L;
    private static final Long AUTHOR = 9L;
    private static final Long VIEWER = 7L;

    @BeforeEach
    void setUp() {
        AnswerAssembler assembler = new AnswerAssembler(userService, categoryRepository,
                tagRepository, questionTagRepository, likeRepository, collectRepository);
        service = new QuestionApplicationService(questionRepository, answerRepository,
                commentRepository, questionTagRepository, tagRepository, likeRepository,
                collectRepository, inviteRepository, categoryRepository, pointsService, assembler);
    }

    // ==================== 夹具 ====================

    private static QaCategory enabledCategory() {
        QaCategory c = new QaCategory();
        c.setId(2L);
        c.setName("财务");
        c.setStatus("0");
        return c;
    }

    private static QaQuestion question(Long id, Long authorId) {
        QaQuestion q = new QaQuestion();
        q.setId(id);
        q.setTitle("如何报销差旅费");
        q.setContent("<p>正文</p>");
        q.setCategoryId(2L);
        q.setAuthorId(authorId);
        q.setStatus("open");
        q.setViewCount(10);
        q.setAnswerCount(3);
        q.setLikeCount(1);
        q.setCollectCount(0);
        q.setBountyStatus("none");
        q.setIsTop("0");
        q.setCreateTime(LocalDateTime.of(2026, 11, 26, 10, 30, 0));
        return q;
    }

    private static QuestionPublishCmd publishCmd() {
        QuestionPublishCmd cmd = new QuestionPublishCmd();
        cmd.setTitle("如何报销差旅费");
        cmd.setContent("<p>你好&nbsp;世界</p>");
        cmd.setCategoryId(2L);
        return cmd;
    }

    private void stubInsertBackfill() {
        doAnswer(inv -> {
            QaQuestion q = inv.getArgument(0);
            q.setId(QID);
            return 1;
        }).when(questionRepository).insert(any(QaQuestion.class));
    }

    private void stubAccount(int available) {
        PointsAccountVO account = new PointsAccountVO();
        account.setUserId(AUTHOR);
        account.setAvailablePoints(available);
        when(pointsService.getAccount(AUTHOR)).thenReturn(account);
    }

    private static UserDTO user(Long id, String nickName) {
        UserDTO u = new UserDTO();
        u.setUserId(id);
        u.setNickName(nickName);
        return u;
    }

    private static QaTag tag(Long id, String name) {
        QaTag t = new QaTag();
        t.setId(id);
        t.setName(name);
        t.setUseCount(5);
        return t;
    }

    // ==================== publish：积分与落库口径 ====================

    @Test
    @DisplayName("publish 余额不足：抛 ServiceException 且问题不落库")
    void publishInsufficientBalanceNeverInserts() {
        QuestionPublishCmd cmd = publishCmd();
        cmd.setBountyPoints(50);
        cmd.setBountyDeadline(LocalDateTime.now().plusDays(7));
        when(categoryRepository.selectById(2L)).thenReturn(enabledCategory());
        stubAccount(10);

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.publish(cmd, AUTHOR, "张三"));
        assertEquals("积分不足，无法悬赏", ex.getMessage());
        verify(questionRepository, never()).insert(any(QaQuestion.class));
        verify(pointsService, never()).freezeReward(anyLong(), anyLong(), anyInt(), anyString());
        verify(pointsService, never()).grantReward(anyLong(), anyString(), anyString(), anyLong(), anyInt(), anyString());
    }

    @Test
    @DisplayName("publish 冻结竞态失败：IllegalStateException 包装为 ServiceException，不写悬赏列")
    void publishFreezeRaceWrapped() {
        QuestionPublishCmd cmd = publishCmd();
        cmd.setBountyPoints(50);
        cmd.setBountyDeadline(LocalDateTime.now().plusDays(7));
        when(categoryRepository.selectById(2L)).thenReturn(enabledCategory());
        stubAccount(1000);
        stubInsertBackfill();
        when(pointsService.freezeReward(AUTHOR, QID, 50, "张三"))
                .thenThrow(new IllegalStateException("积分不足，无法悬赏 50 积分"));

        ServiceException ex = assertThrows(ServiceException.class,
                () -> service.publish(cmd, AUTHOR, "张三"));
        assertEquals("积分不足，无法悬赏", ex.getMessage());
        verify(questionRepository, never()).updateBounty(any(QaQuestion.class));
        verify(pointsService, never()).grantReward(anyLong(), anyString(), anyString(), anyLong(), anyInt(), anyString());
    }

    @Test
    @DisplayName("publish 成功：去标签纯文本、标签 trim 去重找或建、QA_ASK +2")
    void publishSuccessNormalizesTagsAndGrants() {
        QuestionPublishCmd cmd = publishCmd();
        cmd.setTitle("  如何报销差旅费  ");
        cmd.setTags(List.of(" java ", "java", "Spring"));
        when(categoryRepository.selectById(2L)).thenReturn(enabledCategory());
        stubInsertBackfill();
        when(tagRepository.selectByName("java")).thenReturn(tag(11L, "java"));
        when(tagRepository.selectByName("Spring")).thenReturn(null);
        doAnswer(inv -> {
            QaTag t = inv.getArgument(0);
            t.setId(12L);
            return true;
        }).when(tagRepository).insertIfAbsent(any(QaTag.class));

        Long id = service.publish(cmd, AUTHOR, "张三");

        assertEquals(QID, id);
        ArgumentCaptor<QaQuestion> captor = ArgumentCaptor.forClass(QaQuestion.class);
        verify(questionRepository).insert(captor.capture());
        QaQuestion saved = captor.getValue();
        assertEquals("如何报销差旅费", saved.getTitle());
        assertEquals("你好 世界", saved.getContentText());
        assertEquals("open", saved.getStatus());
        assertEquals("none", saved.getBountyStatus());
        assertEquals(AUTHOR, saved.getAuthorId());

        ArgumentCaptor<QaTag> tagCaptor = ArgumentCaptor.forClass(QaTag.class);
        verify(tagRepository).insertIfAbsent(tagCaptor.capture());
        assertEquals("Spring", tagCaptor.getValue().getName());
        assertEquals(0, tagCaptor.getValue().getUseCount());
        verify(questionTagRepository).insertBatch(QID, List.of(11L, 12L));
        verify(tagRepository).incrUseCount(11L, 1);
        verify(tagRepository).incrUseCount(12L, 1);
        verify(pointsService).grantReward(AUTHOR, "张三", "QA_ASK", QID, 2, "发布提问");
        verify(pointsService, never()).freezeReward(anyLong(), anyLong(), anyInt(), anyString());
    }

    @Test
    @DisplayName("publish 入库前清洗富文本：script/onclick 被移除，正文保留")
    void publishSanitizesContentBeforePersist() {
        QuestionPublishCmd cmd = publishCmd();
        cmd.setContent("<p onclick=\"alert(1)\">正常正文<script>alert(2)</script></p>");
        when(categoryRepository.selectById(2L)).thenReturn(enabledCategory());
        stubInsertBackfill();

        service.publish(cmd, AUTHOR, "张三");

        ArgumentCaptor<QaQuestion> captor = ArgumentCaptor.forClass(QaQuestion.class);
        verify(questionRepository).insert(captor.capture());
        String saved = captor.getValue().getContent();
        assertFalse(saved.contains("<script"), "script 标签必须被清洗");
        assertFalse(saved.contains("onclick"), "事件属性必须被清洗");
        assertTrue(saved.contains("正常正文"), "正常文本必须保留");
    }

    @Test
    @DisplayName("publish 带悬赏：先落库拿 id 再冻结，updateBounty 写 active")
    void publishWithBountyFreezesAfterInsert() {
        QuestionPublishCmd cmd = publishCmd();
        cmd.setBountyPoints(30);
        LocalDateTime deadline = LocalDateTime.now().plusDays(7);
        cmd.setBountyDeadline(deadline);
        when(categoryRepository.selectById(2L)).thenReturn(enabledCategory());
        stubAccount(1000);
        stubInsertBackfill();
        when(pointsService.freezeReward(AUTHOR, QID, 30, "张三")).thenReturn(true);

        Long id = service.publish(cmd, AUTHOR, "张三");

        assertEquals(QID, id);
        verify(pointsService).freezeReward(AUTHOR, QID, 30, "张三");
        ArgumentCaptor<QaQuestion> captor = ArgumentCaptor.forClass(QaQuestion.class);
        verify(questionRepository).updateBounty(captor.capture());
        assertEquals("active", captor.getValue().getBountyStatus());
        assertEquals(30, captor.getValue().getBountyPoints());
        assertEquals(deadline, captor.getValue().getBountyDeadline());
        verify(pointsService).grantReward(AUTHOR, "张三", "QA_ASK", QID, 2, "发布提问");
    }

    @Test
    @DisplayName("publish 校验：标题空/超长、正文空、标签超量超长、悬赏截止过期均拒绝")
    void publishValidation() {
        QuestionPublishCmd blankTitle = publishCmd();
        blankTitle.setTitle("  ");
        assertThrows(ServiceException.class, () -> service.publish(blankTitle, AUTHOR, "张三"));

        QuestionPublishCmd longTitle = publishCmd();
        longTitle.setTitle("标".repeat(201));
        assertThrows(ServiceException.class, () -> service.publish(longTitle, AUTHOR, "张三"));

        QuestionPublishCmd blankContent = publishCmd();
        blankContent.setContent("<p></p>");
        assertThrows(ServiceException.class, () -> service.publish(blankContent, AUTHOR, "张三"));

        QuestionPublishCmd noCategory = publishCmd();
        noCategory.setCategoryId(null);
        assertThrows(ServiceException.class, () -> service.publish(noCategory, AUTHOR, "张三"));

        QuestionPublishCmd hugeContent = publishCmd();
        hugeContent.setContent("字".repeat(50001));
        ServiceException tooLong = assertThrows(ServiceException.class,
                () -> service.publish(hugeContent, AUTHOR, "张三"));
        assertEquals("问题正文不能超过50000字", tooLong.getMessage());

        verify(questionRepository, never()).insert(any(QaQuestion.class));
    }

    @Test
    @DisplayName("publish 校验：停用分类与超量标签拒绝")
    void publishRejectsDisabledCategoryAndTooManyTags() {
        QaCategory disabled = enabledCategory();
        disabled.setStatus("1");
        when(categoryRepository.selectById(2L)).thenReturn(disabled);
        assertThrows(ServiceException.class, () -> service.publish(publishCmd(), AUTHOR, "张三"));

        QaCategory enabled = enabledCategory();
        when(categoryRepository.selectById(2L)).thenReturn(enabled);
        QuestionPublishCmd sixTags = publishCmd();
        sixTags.setTags(List.of("a", "b", "c", "d", "e", "f"));
        assertThrows(ServiceException.class, () -> service.publish(sixTags, AUTHOR, "张三"));

        QuestionPublishCmd longTag = publishCmd();
        longTag.setTags(List.of("签".repeat(21)));
        assertThrows(ServiceException.class, () -> service.publish(longTag, AUTHOR, "张三"));

        QuestionPublishCmd expired = publishCmd();
        expired.setBountyPoints(10);
        expired.setBountyDeadline(LocalDateTime.now().minusDays(1));
        assertThrows(ServiceException.class, () -> service.publish(expired, AUTHOR, "张三"));

        verify(questionRepository, never()).insert(any(QaQuestion.class));
    }

    // ==================== like / collect 幂等 ====================

    @Test
    @DisplayName("like 已赞再赞：直接返回，不重复插记录不重复计数")
    void likeAlreadyLikedIdempotent() {
        when(questionRepository.selectById(QID)).thenReturn(question(QID, AUTHOR));
        when(likeRepository.insertIfAbsent(any())).thenReturn(false);

        service.like(QID, VIEWER);

        verify(likeRepository, times(1)).insertIfAbsent(any());
        verify(questionRepository, never()).incrLikeCount(anyLong(), anyInt());
    }

    @Test
    @DisplayName("like 首赞：插记录 + incrLikeCount(+1) 仅一次；unlike 未赞直接返回")
    void likeNewIncrementsOnceAndUnlikeNoop() {
        when(questionRepository.selectById(QID)).thenReturn(question(QID, AUTHOR));
        when(likeRepository.insertIfAbsent(any())).thenReturn(true);

        service.like(QID, VIEWER);

        verify(likeRepository, times(1)).insertIfAbsent(any());
        verify(questionRepository, times(1)).incrLikeCount(QID, 1);

        // 未赞时条件更新影响 0 行，不扣计数
        when(likeRepository.softDelete(VIEWER, "question", QID)).thenReturn(0);
        service.unlike(QID, VIEWER);
        verify(likeRepository, times(1)).softDelete(VIEWER, "question", QID);
        verify(questionRepository, never()).incrLikeCount(QID, -1);
    }

    @Test
    @DisplayName("unlike 已赞：softDelete + incrLikeCount(-1) 各一次")
    void unlikeAlreadyLikedDecrements() {
        when(questionRepository.selectById(QID)).thenReturn(question(QID, AUTHOR));
        when(likeRepository.softDelete(VIEWER, "question", QID)).thenReturn(1);

        service.unlike(QID, VIEWER);

        verify(likeRepository, times(1)).softDelete(VIEWER, "question", QID);
        verify(questionRepository, times(1)).incrLikeCount(QID, -1);
        verify(questionRepository, never()).incrLikeCount(QID, 1);
    }

    @Test
    @DisplayName("collect 首藏计数 +1，已藏再藏幂等；点赞收藏均不计积分")
    void collectIdempotentNoPoints() {
        when(questionRepository.selectById(QID)).thenReturn(question(QID, AUTHOR));
        when(collectRepository.insertIfAbsent(any())).thenReturn(true, false);

        service.collect(QID, VIEWER);
        service.collect(QID, VIEWER);

        verify(collectRepository, times(2)).insertIfAbsent(any());
        verify(questionRepository, times(1)).incrCollectCount(QID, 1);
        verify(pointsService, never()).grantReward(anyLong(), anyString(), anyString(), anyLong(), anyInt(), anyString());
    }

    @Test
    @DisplayName("uncollect 已藏：softDelete + incrCollectCount(-1) 各一次")
    void uncollectAlreadyCollectedDecrements() {
        when(questionRepository.selectById(QID)).thenReturn(question(QID, AUTHOR));
        when(collectRepository.softDelete(VIEWER, QID)).thenReturn(1);

        service.uncollect(QID, VIEWER);

        verify(collectRepository, times(1)).softDelete(VIEWER, QID);
        verify(questionRepository, times(1)).incrCollectCount(QID, -1);
        verify(questionRepository, never()).incrCollectCount(QID, 1);
    }

    // ==================== close：悬赏退还守卫 ====================

    @Test
    @DisplayName("close active 悬赏：refundIfActive=1 才退还积分")
    void closeActiveBountyRefunds() {
        QaQuestion q = question(QID, AUTHOR);
        q.setBountyStatus("active");
        q.setBountyPoints(30);
        when(questionRepository.selectById(QID)).thenReturn(q);
        when(questionRepository.refundIfActive(QID)).thenReturn(1);
        when(questionRepository.closeById(QID)).thenReturn(1);
        when(pointsService.refundReward(AUTHOR, QID, 30, "张三")).thenReturn(true);
        when(userService.selectListByIds(List.of(AUTHOR))).thenReturn(List.of(user(AUTHOR, "张三")));

        service.close(QID, AUTHOR, false);

        verify(questionRepository).closeById(QID);
        verify(pointsService).refundReward(AUTHOR, QID, 30, "张三");
    }

    @Test
    @DisplayName("close 守卫=0（并发已退）：不重复退还；非作者非管理员禁止关闭")
    void closeGuardZeroNoRefundAndPermission() {
        QaQuestion q = question(QID, AUTHOR);
        q.setBountyStatus("active");
        q.setBountyPoints(30);
        when(questionRepository.selectById(QID)).thenReturn(q);
        when(questionRepository.refundIfActive(QID)).thenReturn(0);
        when(questionRepository.closeById(QID)).thenReturn(1);

        service.close(QID, AUTHOR, false);
        verify(pointsService, never()).refundReward(anyLong(), anyLong(), anyInt(), anyString());

        assertThrows(ServiceException.class, () -> service.close(QID, VIEWER, false));
        verify(questionRepository, times(1)).closeById(QID);
    }

    // ==================== delete：七表级联 ====================

    @Test
    @DisplayName("delete 级联软删：question/answers/comments/tag 关联/likes(问题+回答)/collects/invites 逐表对账")
    void deleteCascadesAllTables() {
        when(questionRepository.selectById(QID)).thenReturn(question(QID, AUTHOR));
        when(questionRepository.softDeleteById(QID)).thenReturn(1);
        QaAnswer a1 = new QaAnswer();
        a1.setId(301L);
        QaAnswer a2 = new QaAnswer();
        a2.setId(302L);
        when(answerRepository.selectByQuestionId(QID)).thenReturn(List.of(a1, a2));

        service.delete(QID, AUTHOR, false);

        verify(questionRepository).softDeleteById(QID);
        verify(answerRepository).softDeleteByQuestionId(QID);
        verify(commentRepository).softDeleteByQuestionId(QID);
        verify(questionTagRepository).softDeleteByQuestionId(QID);
        verify(likeRepository).softDeleteByTarget("question", QID);
        // 回答点赞不在 question 口径内，必须按回答 id 批量清理，否则删问题后留下活跃孤儿行
        verify(likeRepository).softDeleteByTargets("answer", List.of(301L, 302L));
        verify(collectRepository).softDeleteByQuestionId(QID);
        verify(inviteRepository).softDeleteByQuestionId(QID);
        // 顺序钉死：评论级联依赖 del_flag='0' 的回答 ids，先删回答会同事务读己写查空、回答评论残留
        InOrder order = inOrder(commentRepository, answerRepository);
        order.verify(commentRepository).softDeleteByQuestionId(QID);
        order.verify(answerRepository).softDeleteByQuestionId(QID);
    }

    @Test
    @DisplayName("delete active 悬赏：先幂等退还冻结积分，再软删；关联标签 use_count 逐个回减")
    void deleteRefundsActiveBountyAndDecrementsTags() {
        QaQuestion q = question(QID, AUTHOR);
        q.setBountyStatus("active");
        q.setBountyPoints(30);
        when(questionRepository.selectById(QID)).thenReturn(q);
        when(questionRepository.refundIfActive(QID)).thenReturn(1);
        when(pointsService.refundReward(AUTHOR, QID, 30, "张三")).thenReturn(true);
        when(userService.selectListByIds(List.of(AUTHOR))).thenReturn(List.of(user(AUTHOR, "张三")));
        when(questionTagRepository.selectTagIdsByQuestionId(QID)).thenReturn(List.of(11L, 12L));
        when(questionRepository.softDeleteById(QID)).thenReturn(1);

        service.delete(QID, AUTHOR, false);

        verify(questionRepository).refundIfActive(QID);
        verify(pointsService).refundReward(AUTHOR, QID, 30, "张三");
        verify(questionRepository).softDeleteById(QID);
        verify(tagRepository).incrUseCount(11L, -1);
        verify(tagRepository).incrUseCount(12L, -1);
    }

    @Test
    @DisplayName("delete 退还失败：抛异常且问题不软删（事务回滚保冻结状态可重试）")
    void deleteRefundFailureAborts() {
        QaQuestion q = question(QID, AUTHOR);
        q.setBountyStatus("active");
        q.setBountyPoints(30);
        when(questionRepository.selectById(QID)).thenReturn(q);
        when(questionRepository.refundIfActive(QID)).thenReturn(1);
        when(pointsService.refundReward(AUTHOR, QID, 30, "张三")).thenReturn(false);
        when(userService.selectListByIds(List.of(AUTHOR))).thenReturn(List.of(user(AUTHOR, "张三")));

        assertThrows(ServiceException.class, () -> service.delete(QID, AUTHOR, false));
        verify(questionRepository, never()).softDeleteById(anyLong());
    }

    @Test
    @DisplayName("delete 条件软删 0 行（并发已删）：短路不重复级联，标签计数不重复回减")
    void deleteSoftDeleteZeroShortCircuits() {
        when(questionRepository.selectById(QID)).thenReturn(question(QID, AUTHOR));
        when(questionTagRepository.selectTagIdsByQuestionId(QID)).thenReturn(List.of(11L));
        when(questionRepository.softDeleteById(QID)).thenReturn(0);

        service.delete(QID, AUTHOR, false);

        verify(tagRepository, never()).incrUseCount(anyLong(), anyInt());
        verify(answerRepository, never()).softDeleteByQuestionId(anyLong());
    }

    @Test
    @DisplayName("delete 非作者非管理员：拒绝且不动任何表")
    void deleteForbiddenForStranger() {
        when(questionRepository.selectById(QID)).thenReturn(question(QID, AUTHOR));

        assertThrows(ServiceException.class, () -> service.delete(QID, VIEWER, false));
        verify(questionRepository, never()).softDeleteById(anyLong());
        verify(answerRepository, never()).softDeleteByQuestionId(anyLong());
    }

    // ==================== 列表组装：禁 N+1 ====================

    @Test
    @DisplayName("page 批量组装：用户/分类/标签/赞/藏各一次批量查询，pageSize 上限 100")
    void pageAssemblesInBatch() {
        QaQuestion q1 = question(201L, AUTHOR);
        QaQuestion q2 = question(202L, 8L);
        q2.setCategoryId(3L);
        QuestionQuery query = new QuestionQuery();
        query.setPageNum(1);
        query.setPageSize(500);
        when(questionRepository.page("latest", null, null, null, null, 1, 100))
                .thenReturn(PageResult.of(List.of(q1, q2), 2, 1, 100));
        when(userService.selectListByIds(anyList())).thenReturn(List.of(user(AUTHOR, "张三"), user(8L, "李四")));
        QaCategory c3 = new QaCategory();
        c3.setId(3L);
        c3.setName("人事");
        when(categoryRepository.selectByIds(anyList())).thenReturn(List.of(enabledCategory(), c3));
        QaQuestionTag rel = new QaQuestionTag();
        rel.setQuestionId(201L);
        rel.setTagId(11L);
        when(questionTagRepository.selectByQuestionIds(anyList())).thenReturn(List.of(rel));
        when(tagRepository.selectByIds(anyList())).thenReturn(List.of(tag(11L, "java")));
        when(likeRepository.selectLikedTargetIds(eq(VIEWER), eq("question"), anyList())).thenReturn(Set.of(201L));
        when(collectRepository.selectCollectedQuestionIds(eq(VIEWER), anyList())).thenReturn(Set.of(202L));

        PageResult<QuestionVO> result = service.page(query, VIEWER);

        assertEquals(2, result.getRows().size());
        QuestionVO vo1 = result.getRows().get(0);
        assertEquals("201", vo1.getId());
        assertEquals("张三", vo1.getAuthorName());
        assertEquals("财务", vo1.getCategoryName());
        assertEquals(List.of("java"), vo1.getTags());
        assertTrue(vo1.getIsLiked());
        assertFalse(vo1.getIsCollected());
        assertEquals("2026-11-26 10:30:00", vo1.getCreateTime());
        assertEquals(10, vo1.getViewCount());
        QuestionVO vo2 = result.getRows().get(1);
        assertEquals("李四", vo2.getAuthorName());
        assertEquals("人事", vo2.getCategoryName());
        assertFalse(vo2.getIsLiked());
        assertTrue(vo2.getIsCollected());
        verify(userService, times(1)).selectListByIds(anyList());
        verify(categoryRepository, times(1)).selectByIds(anyList());
        verify(questionTagRepository, times(1)).selectByQuestionIds(anyList());
        verify(tagRepository, times(1)).selectByIds(anyList());
        verify(likeRepository, times(1)).selectLikedTargetIds(eq(VIEWER), eq("question"), anyList());
        verify(collectRepository, times(1)).selectCollectedQuestionIds(eq(VIEWER), anyList());
    }

    @Test
    @DisplayName("page status 透传仓储（管理端问题管理服务端真过滤，不再当前页本地过滤）")
    void pagePassesStatusToRepository() {
        QuestionQuery query = new QuestionQuery();
        query.setStatus("resolved");
        when(questionRepository.page("latest", null, null, null, "resolved", 1, 10))
                .thenReturn(PageResult.of(List.of(), 0, 1, 10));

        PageResult<QuestionVO> result = service.page(query, VIEWER);

        assertEquals(0L, result.getTotal());
        verify(questionRepository).page("latest", null, null, null, "resolved", 1, 10);
    }

    @Test
    @DisplayName("detail：浏览数 +1，附件 JSON 解析为 AttachmentVO，当前用户赞/藏标记")
    void detailParsesAttachmentsAndIncrView() {
        QaQuestion q = question(QID, AUTHOR);
        q.setAttachments("[{\"id\":\"1\",\"fileName\":\"a.pdf\",\"fileHref\":\"/profile/a.pdf\"}]");
        when(questionRepository.selectById(QID)).thenReturn(q);
        when(userService.selectListByIds(anyList())).thenReturn(List.of(user(AUTHOR, "张三")));
        when(categoryRepository.selectByIds(anyList())).thenReturn(List.of(enabledCategory()));
        when(questionTagRepository.selectByQuestionIds(anyList())).thenReturn(List.of());
        when(likeRepository.selectLikedTargetIds(eq(VIEWER), eq("question"), anyList())).thenReturn(Set.of(QID));
        when(collectRepository.selectCollectedQuestionIds(eq(VIEWER), anyList())).thenReturn(Set.of());

        QuestionDetailVO vo = service.detail(QID, VIEWER);

        verify(questionRepository).incrViewCount(QID);
        assertEquals("<p>正文</p>", vo.getContent());
        assertEquals(1, vo.getAttachments().size());
        AttachmentVO att = vo.getAttachments().get(0);
        assertEquals("1", att.getId());
        assertEquals("a.pdf", att.getFileName());
        assertEquals("/profile/a.pdf", att.getFileHref());
        assertTrue(vo.getIsLiked());
        assertFalse(vo.getIsCollected());
        assertEquals(11, vo.getViewCount());
    }

    // ==================== update：标签差量 ====================

    @Test
    @DisplayName("update 标签全量重建：useCount 只对差量增减，不变的不动")
    void updateRebuildsTagsWithDelta() {
        when(questionRepository.selectById(QID)).thenReturn(question(QID, AUTHOR));
        when(categoryRepository.selectById(2L)).thenReturn(enabledCategory());
        when(questionTagRepository.selectTagIdsByQuestionId(QID)).thenReturn(List.of(11L, 12L));
        when(tagRepository.selectByName("java")).thenReturn(tag(11L, "java"));
        when(tagRepository.selectByName("Boot")).thenReturn(null);
        doAnswer(inv -> {
            QaTag t = inv.getArgument(0);
            t.setId(13L);
            return true;
        }).when(tagRepository).insertIfAbsent(any(QaTag.class));

        QuestionUpdateCmd cmd = new QuestionUpdateCmd();
        cmd.setTitle("新标题");
        cmd.setContent("<p>新正文</p>");
        cmd.setCategoryId(2L);
        cmd.setTags(List.of("java", "Boot"));

        service.update(QID, cmd, AUTHOR);

        verify(questionRepository).updateContent(any(QaQuestion.class));
        verify(questionTagRepository).softDeleteByQuestionId(QID);
        verify(questionTagRepository).insertBatch(QID, List.of(11L, 13L));
        verify(tagRepository).incrUseCount(12L, -1);
        verify(tagRepository).incrUseCount(13L, 1);
        verify(tagRepository, never()).incrUseCount(eq(11L), anyInt());
    }

    // ==================== myCollects / similar ====================

    @Test
    @DisplayName("myCollects：按收藏分页顺序批量取问题组装，不乱序")
    void myCollectsKeepsCollectOrder() {
        QaCollect c1 = new QaCollect();
        c1.setQuestionId(202L);
        QaCollect c2 = new QaCollect();
        c2.setQuestionId(201L);
        when(collectRepository.pageByUser(VIEWER, 1, 10))
                .thenReturn(PageResult.of(List.of(c1, c2), 2, 1, 10));
        when(questionRepository.selectByIds(anyList()))
                .thenReturn(List.of(question(201L, AUTHOR), question(202L, AUTHOR)));
        when(userService.selectListByIds(anyList())).thenReturn(List.of(user(AUTHOR, "张三")));
        when(categoryRepository.selectByIds(anyList())).thenReturn(List.of(enabledCategory()));
        when(questionTagRepository.selectByQuestionIds(anyList())).thenReturn(List.of());
        when(likeRepository.selectLikedTargetIds(eq(VIEWER), eq("question"), anyList())).thenReturn(Set.of());
        when(collectRepository.selectCollectedQuestionIds(eq(VIEWER), anyList())).thenReturn(Set.of(201L, 202L));

        PageResult<QuestionVO> result = service.myCollects(VIEWER, 1, 10);

        assertEquals(List.of("202", "201"), result.getRows().stream().map(QuestionVO::getId).toList());
        verify(questionRepository, times(1)).selectByIds(anyList());
    }

    @Test
    @DisplayName("similar：similarByTitle(title,5) 转 BriefVO；空标题不打库")
    void similarDelegatesWithLimitFive() {
        when(questionRepository.similarByTitle("报销", 5)).thenReturn(List.of(question(201L, AUTHOR)));

        var briefs = service.similar("报销");

        assertEquals(1, briefs.size());
        assertEquals("201", briefs.get(0).getId());
        assertEquals("如何报销差旅费", briefs.get(0).getTitle());
        assertTrue(service.similar("  ").isEmpty());
        verify(questionRepository, times(1)).similarByTitle(anyString(), anyInt());
    }
}
