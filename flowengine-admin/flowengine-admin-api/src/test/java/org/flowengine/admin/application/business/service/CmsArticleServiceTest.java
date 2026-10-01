package org.flowengine.admin.application.business.service;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.flowengine.admin.application.vo.PageVO;
import org.flowengine.admin.domain.model.business.entity.CmsArticle;
import org.flowengine.admin.infrastructure.business.mapper.CmsArticleMapper;
import org.flowengine.admin.application.business.service.impl.CmsArticleServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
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
 * 20261001-audit: 原测试 mock 的 CmsArticleRepository 在实现中并不存在，
 * 实现基于 CmsArticleMapper（见 CmsArticleServiceImpl），已按真实实现与真实字段改写。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class CmsArticleServiceTest {

    @Mock
    private CmsArticleMapper mapper;

    @InjectMocks
    private CmsArticleServiceImpl articleService;

    private CmsArticle testArticle;

    @BeforeEach
    void setUp() {
        // 创建测试文章对象（字段对齐 sys_cms_article 实体）
        testArticle = new CmsArticle();
        testArticle.setId(1L);
        testArticle.setTitle("测试文章标题");
        testArticle.setContent("这是测试文章内容");
        testArticle.setAuthor("陈伟华");
        testArticle.setColumnId(1L);
        testArticle.setViewCount(100);
        testArticle.setStatus(CmsArticle.STATUS_PUBLISHED);
        testArticle.setCreateTime(LocalDateTime.now());
        testArticle.setUpdateTime(LocalDateTime.now());
    }

    /** 构造带数据的分页结果 */
    private Page<CmsArticle> pageOf(List<CmsArticle> records, long total) {
        Page<CmsArticle> page = new Page<>(1, 10);
        page.setRecords(records);
        page.setTotal(total);
        return page;
    }

    /**
     * 测试文章分页查询业务流程
     */
    @Test
    void testPage_Success() {
        // Arrange
        when(mapper.selectPage(any(Page.class), any(Wrapper.class)))
                .thenReturn(pageOf(Arrays.asList(testArticle), 1L));

        // Act
        PageVO<CmsArticle> result = articleService.page(1, 10, "测试", 1L);

        // Assert
        assertNotNull(result);
        assertEquals(1L, result.getTotal());
        assertEquals(1, result.getList().size());
        assertEquals("测试文章标题", result.getList().get(0).getTitle());
        verify(mapper, times(1)).selectPage(any(Page.class), any(Wrapper.class));
    }

    /**
     * 测试空关键词分页查询
     */
    @Test
    void testPage_EmptyKeyword() {
        // Arrange
        when(mapper.selectPage(any(Page.class), any(Wrapper.class)))
                .thenReturn(pageOf(Arrays.asList(testArticle), 1L));

        // Act
        PageVO<CmsArticle> result = articleService.page(1, 10, null, null);

        // Assert
        assertNotNull(result);
        assertEquals(1L, result.getTotal());
    }

    /**
     * 测试根据ID获取文章详情
     */
    @Test
    void testGetById_Success() {
        // Arrange
        when(mapper.selectById(1L)).thenReturn(testArticle);

        // Act
        CmsArticle result = articleService.getById(1L);

        // Assert
        assertNotNull(result);
        assertEquals(1L, result.getId());
        assertEquals("测试文章标题", result.getTitle());
        assertEquals("这是测试文章内容", result.getContent());
        verify(mapper, times(1)).selectById(1L);
    }

    /**
     * 测试获取不存在的文章
     */
    @Test
    void testGetById_NotFound() {
        // Arrange
        when(mapper.selectById(999L)).thenReturn(null);

        // Act
        CmsArticle result = articleService.getById(999L);

        // Assert
        assertNull(result);
        verify(mapper, times(1)).selectById(999L);
    }

    /**
     * 测试分页查询 - 第二页
     */
    @Test
    void testPage_SecondPage() {
        // Arrange
        when(mapper.selectPage(any(Page.class), any(Wrapper.class)))
                .thenReturn(pageOf(Arrays.asList(testArticle), 15L));

        // Act
        PageVO<CmsArticle> result = articleService.page(2, 10, "测试", 1L);

        // Assert
        assertNotNull(result);
        assertEquals(15L, result.getTotal());
        assertEquals(1, result.getList().size());
    }

    /**
     * 测试按分类ID查询文章
     */
    @Test
    void testPage_ByColumnId() {
        // Arrange
        when(mapper.selectPage(any(Page.class), any(Wrapper.class)))
                .thenReturn(pageOf(Arrays.asList(testArticle), 1L));

        // Act
        PageVO<CmsArticle> result = articleService.page(1, 10, null, 2L);

        // Assert
        assertNotNull(result);
        assertEquals(1L, result.getTotal());
        verify(mapper, times(1)).selectPage(any(Page.class), any(Wrapper.class));
    }

    /**
     * 测试分页查询 - 空结果
     */
    @Test
    void testPage_EmptyResult() {
        // Arrange
        when(mapper.selectPage(any(Page.class), any(Wrapper.class)))
                .thenReturn(pageOf(Arrays.asList(), 0L));

        // Act
        PageVO<CmsArticle> result = articleService.page(1, 10, "不存在的关键词", 1L);

        // Assert
        assertNotNull(result);
        assertEquals(0L, result.getTotal());
        assertTrue(result.getList().isEmpty());
    }
}