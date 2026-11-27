package org.flowengine.answer.application.service;

import org.flowengine.answer.application.dto.CategoryVO;
import org.flowengine.answer.application.dto.TagVO;
import org.flowengine.answer.domain.entity.QaCategory;
import org.flowengine.answer.domain.entity.QaTag;
import org.flowengine.answer.domain.repository.CategoryRepository;
import org.flowengine.answer.domain.repository.TagRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 元数据应用服务测试（Task 10）。
 * 20261126-chenweihua：纯 Mockito 单测——启用分类走 selectEnabled、热门标签钉死前 20（需求说明逐字）。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@DisplayName("问答元数据应用服务")
class MetaApplicationServiceTest {

    @Mock
    private CategoryRepository categoryRepository;
    @Mock
    private TagRepository tagRepository;

    private MetaApplicationService service;

    @BeforeEach
    void setUp() {
        service = new MetaApplicationService(categoryRepository, tagRepository);
    }

    @Test
    @DisplayName("enabledCategories 只读转发 selectEnabled（启用分类，sort 升序在仓储）")
    void enabledCategoriesDelegates() {
        QaCategory c = new QaCategory();
        c.setId(301L);
        c.setName("差旅报销");
        when(categoryRepository.selectEnabled()).thenReturn(List.of(c));

        List<CategoryVO> result = service.enabledCategories();

        assertEquals(1, result.size());
        assertEquals("差旅报销", result.get(0).getName());
        assertEquals("301", result.get(0).getId());
        verify(categoryRepository).selectEnabled();
    }

    @Test
    @DisplayName("hotTags 钉死 selectHot(20)（brief：热门标签前 20）")
    void hotTagsLimit20() {
        QaTag t = new QaTag();
        t.setId(401L);
        t.setName("报销");
        when(tagRepository.selectHot(20)).thenReturn(List.of(t));

        List<TagVO> result = service.hotTags();

        assertEquals(1, result.size());
        verify(tagRepository).selectHot(20);
    }
}
