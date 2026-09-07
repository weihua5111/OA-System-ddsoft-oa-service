package org.flowengine.admin.application.business.service;

import org.flowengine.admin.application.vo.PageVO;
import org.flowengine.admin.domain.model.business.entity.CmsArticle;
import org.flowengine.admin.domain.model.business.repository.CmsArticleRepository;
import org.flowengine.admin.application.business.service.impl.CmsArticleServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * CMS文章服务测试
 * 测试内容管理业务流程：文章分页查询、详情获取等
 *
 * @author 陈伟华
 * @since 2026-09-07
 */
@ExtendWith(MockitoExtension.class)
class CmsArticleServiceTest {

    @Mock
    private CmsArticleRepository articleRepository;

    @InjectMocks
    private CmsArticleServiceImpl articleService;

    private CmsArticle testArticle;

    @BeforeEach
    void setUp() {
        // 创建测试文章对象
        testArticle = new CmsArticle();
        testArticle.setId(1L);
        testArticle.setTitle("测试文章标题");
        testArticle.setContent("这是测试文章内容");
        testArticle.setAuthor("陈伟华");
        testArticle.setCategoryId(1L);
        testArticle.setViews(100);
        testArticle.setStatus(1);
        testArticle.setCreateTime(LocalDateTime.now());
        testArticle.setUpdateTime(LocalDateTime.now());
    }

    /**
     * 测试文章分页查询业务流程
     */
    @Test
    void testPage_Success() {
        // Arrange
        List<CmsArticle> articles = Arrays.asList(testArticle);
        when(articleRepository.findPage(anyInt(), anyInt(), anyString(), anyLong()))
                .thenReturn(articles);
        when(articleRepository.countByCondition(anyString(), anyLong()))
                .thenReturn(1L);

        // Act
        PageVO<CmsArticle> result = articleService.page(1, 10, "测试", 1L);

        // Assert
        assertNotNull(result);
        assertEquals(1, result.getTotal());
        assertEquals(1, result.getRecords().size());
        assertEquals("测试文章标题", result.getRecords().get(0).getTitle());
        verify(articleRepository, times(1)).findPage(eq(1), eq(10), eq("测试"), eq(1L));
    }

    /**
     * 测试空关键词分页查询
     */
    @Test
    void testPage_EmptyKeyword() {
        // Arrange
        when(articleRepository.findPage(anyInt(), anyInt(), isNull(), isNull()))
                .thenReturn(Arrays.asList(testArticle));
        when(articleRepository.countByCondition(isNull(), isNull()))
                .thenReturn(1L);

        // Act
        PageVO<CmsArticle> result = articleService.page(1, 10, null, null);

        // Assert
        assertNotNull(result);
        assertEquals(1, result.getTotal());
    }

    /**
     * 测试根据ID获取文章详情
     */
    @Test
    void testGetById_Success() {
        // Arrange
        when(articleRepository.findById(1L)).thenReturn(testArticle);

        // Act
        CmsArticle result = articleService.getById(1L);

        // Assert
        assertNotNull(result);
        assertEquals(1L, result.getId());
        assertEquals("测试文章标题", result.getTitle());
        assertEquals("这是测试文章内容", result.getContent());
        verify(articleRepository, times(1)).findById(1L);
    }

    /**
     * 测试获取不存在的文章
     */
    @Test
    void testGetById_NotFound() {
        // Arrange
        when(articleRepository.findById(999L)).thenReturn(null);

        // Act
        CmsArticle result = articleService.getById(999L);

        // Assert
        assertNull(result);
        verify(articleRepository, times(1)).findById(999L);
    }

    /**
     * 测试分页查询 - 第二页
     */
    @Test
    void testPage_SecondPage() {
        // Arrange
        when(articleRepository.findPage(eq(2), eq(10), anyString(), anyLong()))
                .thenReturn(Arrays.asList(testArticle));
        when(articleRepository.countByCondition(anyString(), anyLong()))
                .thenReturn(15L);

        // Act
        PageVO<CmsArticle> result = articleService.page(2, 10, "测试", 1L);

        // Assert
        assertNotNull(result);
        assertEquals(15L, result.getTotal());
        assertEquals(1, result.getRecords().size());
    }

    /**
     * 测试按分类ID查询文章
     */
    @Test
    void testPage_ByCategoryId() {
        // Arrange
        when(articleRepository.findPage(anyInt(), anyInt(), isNull(), eq(2L)))
                .thenReturn(Arrays.asList(testArticle));
        when(articleRepository.countByCondition(isNull(), eq(2L)))
                .thenReturn(1L);

        // Act
        PageVO<CmsArticle> result = articleService.page(1, 10, null, 2L);

        // Assert
        assertNotNull(result);
        assertEquals(1, result.getTotal());
        verify(articleRepository, times(1)).findPage(eq(1), eq(10), isNull(), eq(2L));
    }

    /**
     * 测试分页查询 - 空结果
     */
    @Test
    void testPage_EmptyResult() {
        // Arrange
        when(articleRepository.findPage(anyInt(), anyInt(), anyString(), anyLong()))
                .thenReturn(Arrays.asList());
        when(articleRepository.countByCondition(anyString(), anyLong()))
                .thenReturn(0L);

        // Act
        PageVO<CmsArticle> result = articleService.page(1, 10, "不存在的关键词", 1L);

        // Assert
        assertNotNull(result);
        assertEquals(0L, result.getTotal());
        assertTrue(result.getRecords().isEmpty());
    }
}