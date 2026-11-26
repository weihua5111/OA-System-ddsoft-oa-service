package org.flowengine.answer.application.service;

import org.flowengine.answer.application.dto.CategoryCmd;
import org.flowengine.answer.application.dto.QuestionQuery;
import org.flowengine.answer.application.dto.QuestionVO;
import org.flowengine.answer.domain.common.PageResult;
import org.flowengine.answer.domain.entity.QaCategory;
import org.flowengine.answer.domain.entity.QaTag;
import org.flowengine.answer.domain.repository.CategoryRepository;
import org.flowengine.answer.domain.repository.QuestionRepository;
import org.flowengine.answer.domain.repository.TagRepository;
import org.flowengine.common.core.exception.ServiceException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 管理端应用服务测试（Task 10）。
 * 20261126-chenweihua：纯 Mockito 单测，mock 仓储端口与提问服务，不触库不触容器。
 * brief 钉死：name 非空≤50 重名抛；删除保护 countByCategory&gt;0 抛「分类下存在问题，禁止删除」（逐字）；
 * 标签软删不动 question_tag；close/delete 委托提问服务 isAdmin=true。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@DisplayName("问答管理端应用服务")
class AnswerAdminApplicationServiceTest {

    @Mock
    private CategoryRepository categoryRepository;
    @Mock
    private TagRepository tagRepository;
    @Mock
    private QuestionRepository questionRepository;
    @Mock
    private QuestionApplicationService questionApplicationService;

    private AnswerAdminApplicationService service;

    private static final Long CAT_ID = 301L;
    private static final Long TAG_ID = 401L;
    private static final Long QID = 501L;
    private static final Long ADMIN = 1L;

    @BeforeEach
    void setUp() {
        service = new AnswerAdminApplicationService(categoryRepository, tagRepository,
                questionRepository, questionApplicationService);
    }

    // ==================== 夹具 ====================

    private static QaCategory category(Long id, String name) {
        QaCategory c = new QaCategory();
        c.setId(id);
        c.setName(name);
        c.setSort(0);
        c.setStatus("0");
        return c;
    }

    private static CategoryCmd cmd(String name, Integer sort, String status) {
        CategoryCmd cmd = new CategoryCmd();
        cmd.setName(name);
        cmd.setSort(sort);
        cmd.setStatus(status);
        return cmd;
    }

    // ==================== 分类 CRUD ====================

    @Test
    @DisplayName("createCategory 成功：trim、sort 缺省 0、status 缺省启用，insert 回填 id 返回")
    void createCategorySuccess() {
        when(categoryRepository.existsByName("差旅报销")).thenReturn(false);
        doAnswer(inv -> {
            inv.getArgument(0, QaCategory.class).setId(CAT_ID);
            return 1;
        }).when(categoryRepository).insert(any(QaCategory.class));

        Long id = service.createCategory(cmd(" 差旅报销 ", null, null), ADMIN);

        assertEquals(CAT_ID, id);
        ArgumentCaptor<QaCategory> captor = ArgumentCaptor.forClass(QaCategory.class);
        verify(categoryRepository).insert(captor.capture());
        QaCategory saved = captor.getValue();
        assertEquals("差旅报销", saved.getName());
        assertEquals(0, saved.getSort());
        assertEquals("0", saved.getStatus());
        assertEquals("0", saved.getDelFlag());
        assertEquals(ADMIN, saved.getCreateBy());
    }

    @Test
    @DisplayName("createCategory 校验：name 空/超 50/重名均抛，零 insert")
    void createCategoryValidation() {
        assertThrows(ServiceException.class, () -> service.createCategory(null, ADMIN));
        assertThrows(ServiceException.class, () -> service.createCategory(cmd("  ", null, null), ADMIN));
        assertThrows(ServiceException.class, () -> service.createCategory(cmd("a".repeat(51), null, null), ADMIN));

        when(categoryRepository.existsByName("差旅报销")).thenReturn(true);
        ServiceException e = assertThrows(ServiceException.class,
                () -> service.createCategory(cmd("差旅报销", null, null), ADMIN));
        assertEquals("分类名称已存在", e.getMessage());
        verify(categoryRepository, never()).insert(any());
    }

    @Test
    @DisplayName("createCategory status 白名单：非 0/1 抛")
    void createCategoryStatusWhitelist() {
        assertThrows(ServiceException.class, () -> service.createCategory(cmd("差旅报销", 0, "2"), ADMIN));
        verify(categoryRepository, never()).insert(any());
    }

    @Test
    @DisplayName("updateCategory：改名才查重，sort/status null 保持原值（重建 patch 防静默清空）")
    void updateCategoryKeepsNullFields() {
        QaCategory existing = category(CAT_ID, "差旅报销");
        existing.setSort(5);
        existing.setStatus("1");
        when(categoryRepository.selectById(CAT_ID)).thenReturn(existing);

        service.updateCategory(CAT_ID, cmd("差旅报销", null, null), ADMIN);

        verify(categoryRepository, never()).existsByName(anyString());
        ArgumentCaptor<QaCategory> captor = ArgumentCaptor.forClass(QaCategory.class);
        verify(categoryRepository).update(captor.capture());
        assertEquals(5, captor.getValue().getSort());
        assertEquals("1", captor.getValue().getStatus());
        assertEquals(ADMIN, captor.getValue().getUpdateBy());
    }

    @Test
    @DisplayName("updateCategory：改名为他类已用名抛；分类不存在抛")
    void updateCategoryRenameDupAndMissing() {
        when(categoryRepository.selectById(CAT_ID)).thenReturn(category(CAT_ID, "差旅报销"));
        when(categoryRepository.existsByName("考勤制度")).thenReturn(true);
        ServiceException e = assertThrows(ServiceException.class,
                () -> service.updateCategory(CAT_ID, cmd("考勤制度", null, null), ADMIN));
        assertEquals("分类名称已存在", e.getMessage());
        verify(categoryRepository, never()).update(any());

        when(categoryRepository.selectById(999L)).thenReturn(null);
        assertThrows(ServiceException.class, () -> service.updateCategory(999L, cmd("考勤制度", null, null), ADMIN));
    }

    @Test
    @DisplayName("deleteCategory 保护：countByCategory>0 抛「分类下存在问题，禁止删除」（brief 逐字），零软删")
    void deleteCategoryProtected() {
        when(categoryRepository.selectById(CAT_ID)).thenReturn(category(CAT_ID, "差旅报销"));
        when(questionRepository.countByCategory(CAT_ID)).thenReturn(3);

        ServiceException e = assertThrows(ServiceException.class, () -> service.deleteCategory(CAT_ID));

        assertEquals("分类下存在问题，禁止删除", e.getMessage());
        verify(categoryRepository, never()).softDeleteById(anyLong());
    }

    @Test
    @DisplayName("deleteCategory 成功：无问题引用才软删")
    void deleteCategorySuccess() {
        when(categoryRepository.selectById(CAT_ID)).thenReturn(category(CAT_ID, "差旅报销"));
        when(questionRepository.countByCategory(CAT_ID)).thenReturn(0);

        service.deleteCategory(CAT_ID);

        verify(categoryRepository).softDeleteById(CAT_ID);
    }

    @Test
    @DisplayName("listCategories 走 selectAll（含停用），不是 selectEnabled")
    void listCategoriesUsesSelectAll() {
        when(categoryRepository.selectAll()).thenReturn(List.of(category(CAT_ID, "差旅报销")));

        assertEquals(1, service.listCategories().size());

        verify(categoryRepository).selectAll();
        verify(categoryRepository, never()).selectEnabled();
    }

    // ==================== 标签管理 ====================

    @Test
    @DisplayName("pageTags 归一分页参数（pageNum<1→1，pageSize 上限 100）透传仓储")
    void pageTagsNormalizes() {
        when(tagRepository.page(eq("报销"), anyInt(), anyInt())).thenReturn(PageResult.empty(1, 100));

        service.pageTags("报销", 0, 500);

        verify(tagRepository).page("报销", 1, 100);
    }

    @Test
    @DisplayName("deleteTag 软删：question_tag 关联保留（零级联调用）；不存在抛")
    void deleteTagSoftOnly() {
        QaTag tag = new QaTag();
        tag.setId(TAG_ID);
        tag.setName("报销");
        when(tagRepository.selectByIds(List.of(TAG_ID))).thenReturn(List.of(tag));

        service.deleteTag(TAG_ID);

        verify(tagRepository).softDeleteById(TAG_ID);
        verifyNoInteractions(questionRepository);

        when(tagRepository.selectByIds(List.of(999L))).thenReturn(List.of());
        assertThrows(ServiceException.class, () -> service.deleteTag(999L));
        assertThrows(ServiceException.class, () -> service.deleteTag(null));
    }

    // ==================== 问题治理 ====================

    @Test
    @DisplayName("pageQuestions 复用提问服务 page（同一批量组装管线）")
    void pageQuestionsDelegates() {
        QuestionQuery query = new QuestionQuery();
        PageResult<QuestionVO> page = PageResult.empty(1, 10);
        when(questionApplicationService.page(query, ADMIN)).thenReturn(page);

        assertEquals(page, service.pageQuestions(query, ADMIN));
    }

    @Test
    @DisplayName("markTop：问题存在才 markTop，true→'1' / false→'0'；不存在抛")
    void markTopMapsFlag() {
        org.flowengine.answer.domain.entity.QaQuestion q = new org.flowengine.answer.domain.entity.QaQuestion();
        q.setId(QID);
        when(questionRepository.selectById(QID)).thenReturn(q);

        service.markTop(QID, true);
        service.markTop(QID, false);

        verify(questionRepository).markTop(QID, "1");
        verify(questionRepository).markTop(QID, "0");

        when(questionRepository.selectById(999L)).thenReturn(null);
        assertThrows(ServiceException.class, () -> service.markTop(999L, true));
        assertThrows(ServiceException.class, () -> service.markTop(null, true));
    }

    @Test
    @DisplayName("closeQuestion/deleteQuestion 委托提问服务且 isAdmin=true（权限注解已拦）")
    void closeAndDeleteDelegateWithAdminFlag() {
        service.closeQuestion(QID, ADMIN);
        service.deleteQuestion(QID, ADMIN);

        verify(questionApplicationService).close(QID, ADMIN, true);
        verify(questionApplicationService).delete(QID, ADMIN, true);
    }
}
