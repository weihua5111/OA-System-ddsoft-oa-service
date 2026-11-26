package org.flowengine.answer.infrastructure;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.core.toolkit.GlobalConfigUtils;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.flowengine.answer.domain.entity.QaCategory;
import org.flowengine.answer.infrastructure.mapper.QaCategoryMapper;
import org.flowengine.answer.infrastructure.persistence.QaCategoryPO;
import org.flowengine.answer.infrastructure.repository.impl.CategoryRepositoryImpl;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Collection;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 分类仓储 selectAll 测试（Task 10 新增方法）。
 * 20261126-chenweihua：照 QuestionRepositoryImplTest 形态——@BeforeAll 灌 QaCategoryPO 的
 * TableInfo（lambda 缓存坑），mock Mapper 捕获 wrapper 断言真实渲染的 SQL 条件。
 * selectAll 给管理端：含停用（不带 status 过滤）、带 del_flag 过滤、sort 升序。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@DisplayName("分类仓储 selectAll")
class CategoryRepositoryImplTest {

    @Mock
    private QaCategoryMapper mapper;

    @InjectMocks
    private CategoryRepositoryImpl repository;

    @BeforeAll
    static void initTableInfo() {
        MybatisConfiguration configuration = new MybatisConfiguration();
        configuration.setMapUnderscoreToCamelCase(true);
        GlobalConfigUtils.setGlobalConfig(configuration, GlobalConfigUtils.defaults());
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(configuration, "");
        assistant.setCurrentNamespace(QaCategoryPO.class.getName());
        TableInfoHelper.initTableInfo(assistant, QaCategoryPO.class);
    }

    @Test
    @SuppressWarnings("unchecked")
    @DisplayName("selectAll 含停用：只带 del_flag 过滤不带 status，sort 升序，PO 转实体字段齐全")
    void selectAllIncludesDisabled() {
        QaCategoryPO enabled = new QaCategoryPO();
        enabled.setId(301L);
        enabled.setName("差旅报销");
        enabled.setSort(1);
        enabled.setStatus("0");
        enabled.setDelFlag("0");
        QaCategoryPO disabled = new QaCategoryPO();
        disabled.setId(302L);
        disabled.setName("考勤制度");
        disabled.setSort(2);
        disabled.setStatus("1");
        disabled.setDelFlag("0");
        when(mapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of(enabled, disabled));

        List<QaCategory> result = repository.selectAll();

        assertEquals(2, result.size(), "停用分类也要返回（管理端才能重新启用）");
        assertEquals("差旅报销", result.get(0).getName());
        assertEquals("1", result.get(1).getStatus());

        ArgumentCaptor<LambdaQueryWrapper<QaCategoryPO>> captor = ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(mapper).selectList(captor.capture());
        String sql = captor.getValue().getSqlSegment();
        assertTrue(sql.contains("del_flag ="), "必须带逻辑删过滤：" + sql);
        assertTrue(!sql.contains("status ="), "selectAll 不得带 status 过滤：" + sql);
        assertTrue(sql.contains("ORDER BY"), "sort 升序：" + sql);
        Collection<Object> params = captor.getValue().getParamNameValuePairs().values();
        assertTrue(params.contains("0"), "del_flag='0' 只查未删除");
    }
}
