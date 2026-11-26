package org.flowengine.answer.infrastructure;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.core.toolkit.GlobalConfigUtils;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.flowengine.answer.domain.common.PageResult;
import org.flowengine.answer.domain.entity.QaQuestion;
import org.flowengine.answer.infrastructure.mapper.QaQuestionMapper;
import org.flowengine.answer.infrastructure.persistence.QaQuestionPO;
import org.flowengine.answer.infrastructure.repository.impl.QuestionRepositoryImpl;
import org.junit.jupiter.api.BeforeAll;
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
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

/**
 * 20261126-chenweihua：Task 4 问题仓储 wrapper 真跑单测（照 HrContractRepositoryImplTest 形态）。
 * 纯单测无 Spring/无库：@BeforeAll 灌 QaQuestionPO 的 TableInfo（lambda 缓存坑——
 * 不灌则 LambdaQueryWrapper 解析列名直接抛 "can not find lambda cache"），
 * mock Mapper 捕获 wrapper，断言真实渲染出的 SQL 条件与参数，不是「被调用一次」的空断言。
 *
 * <p>similarByTitle 按控制器裁决弃 similarity()（Windows PG 中文 similarity 恒 0），
 * 改双字 gram ILIKE 重叠：这里钉住 gram 生成口径（相邻双字、去空白标点、去重、上限 8、
 * title 净长 &lt; 2 返回空列表不打库）。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
class QuestionRepositoryImplTest {

    @Mock
    private QaQuestionMapper mapper;

    @InjectMocks
    private QuestionRepositoryImpl repository;

    @BeforeAll
    static void initTableInfo() {
        MybatisConfiguration configuration = new MybatisConfiguration();
        configuration.setMapUnderscoreToCamelCase(true);
        GlobalConfigUtils.setGlobalConfig(configuration, GlobalConfigUtils.defaults());
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(configuration, "");
        assistant.setCurrentNamespace(QaQuestionPO.class.getName());
        TableInfoHelper.initTableInfo(assistant, QaQuestionPO.class);
    }

    private static QaQuestionPO samplePO() {
        QaQuestionPO po = new QaQuestionPO();
        po.setId(101L);
        po.setTitle("如何报销差旅费");
        po.setCategoryId(2L);
        po.setAuthorId(9L);
        po.setStatus("open");
        po.setAnswerCount(3);
        po.setDelFlag("0");
        return po;
    }

    @Test
    @SuppressWarnings("unchecked")
    void selectById_带del_flag过滤_且PO转实体字段齐全() {
        when(mapper.selectOne(any(LambdaQueryWrapper.class))).thenReturn(samplePO());

        QaQuestion q = repository.selectById(101L);

        assertEquals(101L, q.getId());
        assertEquals("如何报销差旅费", q.getTitle());
        assertEquals(2L, q.getCategoryId());
        assertEquals(9L, q.getAuthorId());
        assertEquals("open", q.getStatus());
        assertEquals(3, q.getAnswerCount());

        ArgumentCaptor<LambdaQueryWrapper<QaQuestionPO>> captor = ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(mapper).selectOne(captor.capture());
        String sql = captor.getValue().getSqlSegment();
        assertTrue(sql.contains("id ="), "按 id 定位：" + sql);
        assertTrue(sql.contains("del_flag ="), "必须带逻辑删过滤：" + sql);
        Collection<Object> params = captor.getValue().getParamNameValuePairs().values();
        assertTrue(params.contains(101L), "id 参数化透传");
        assertTrue(params.contains("0"), "del_flag='0' 只查未删除");
    }

    @Test
    @SuppressWarnings("unchecked")
    void selectByIds_批量IN带del_flag过滤_空入参短路不打库() {
        assertTrue(repository.selectByIds(List.of()).isEmpty(), "空 ids 返回空列表");
        assertTrue(repository.selectByIds(null).isEmpty(), "null ids 返回空列表");
        verifyNoInteractions(mapper);

        when(mapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of(samplePO()));

        List<QaQuestion> rows = repository.selectByIds(List.of(101L, 202L));

        assertEquals(1, rows.size());
        assertEquals(101L, rows.get(0).getId());
        ArgumentCaptor<LambdaQueryWrapper<QaQuestionPO>> captor = ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(mapper).selectList(captor.capture());
        String sql = captor.getValue().getSqlSegment();
        assertTrue(sql.contains("id IN"), "批量 IN 一次查回：" + sql);
        assertTrue(sql.contains("del_flag ="), "必须带逻辑删过滤：" + sql);
        Collection<Object> params = captor.getValue().getParamNameValuePairs().values();
        assertTrue(params.contains(101L) && params.contains(202L), "ids 参数化透传");
        assertTrue(params.contains("0"), "del_flag='0' 只查未删除");
    }

    @Test
    @SuppressWarnings("unchecked")
    void softDeleteById_走update显式set_而非物理delete() {
        when(mapper.update(isNull(), any(LambdaUpdateWrapper.class))).thenReturn(1);

        int rows = repository.softDeleteById(101L);

        assertEquals(1, rows);
        ArgumentCaptor<LambdaUpdateWrapper<QaQuestionPO>> captor = ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(mapper).update(isNull(), captor.capture());
        LambdaUpdateWrapper<QaQuestionPO> wrapper = captor.getValue();
        String sqlSet = wrapper.getSqlSet();
        assertTrue(sqlSet.contains("del_flag="), "显式逻辑删 SET：" + sqlSet);
        assertTrue(sqlSet.contains("update_time="), "逻辑删留审计时间：" + sqlSet);
        Collection<Object> params = wrapper.getParamNameValuePairs().values();
        assertTrue(params.contains("1"), "del_flag 置 '1'（SET 参数）");
        String where = wrapper.getSqlSegment();
        assertTrue(where.contains("id ="), "按 id 定位：" + where);
        assertTrue(where.contains("del_flag ="), "只删未删除行：" + where);
        // 除 update 外零交互：绝无 delete/deleteById 物理删
        verifyNoMoreInteractions(mapper);
    }

    @Test
    void refundIfActive_透传影响行数() {
        when(mapper.refundIfActive(101L)).thenReturn(1);
        when(mapper.refundIfActive(202L)).thenReturn(0);

        assertEquals(1, repository.refundIfActive(101L), "active→refunded 命中 1 行才允许退积分");
        assertEquals(0, repository.refundIfActive(202L), "非 active 幂等守卫返回 0，调用方据此跳过退还");
        verify(mapper).refundIfActive(101L);
        verify(mapper).refundIfActive(202L);
        verifyNoMoreInteractions(mapper);
    }

    @Test
    @SuppressWarnings("unchecked")
    void similarByTitle_中文标题生成相邻双字gram() {
        when(mapper.similarByTitle(anyList(), eq(5))).thenReturn(List.of(samplePO()));

        List<QaQuestion> rows = repository.similarByTitle("如何报销差旅费", 5);

        assertEquals(1, rows.size());
        ArgumentCaptor<List<String>> captor = ArgumentCaptor.forClass(List.class);
        verify(mapper).similarByTitle(captor.capture(), eq(5));
        List<String> grams = captor.getValue();
        assertTrue(grams.containsAll(List.of("如何", "何报", "报销", "销差", "差旅", "旅费")),
                "7 字标题应生成全部 6 个相邻双字 gram：" + grams);
        assertTrue(grams.size() <= 8, "gram 上限 8：" + grams);
    }

    @Test
    @SuppressWarnings("unchecked")
    void similarByTitle_gram去重且上限8_去空白标点() {
        when(mapper.similarByTitle(anyList(), eq(3))).thenReturn(List.of());

        // 重复 gram 去重："哈哈哈" 相邻双字只有 哈哈/哈哈 → 去重后 1 个
        repository.similarByTitle("哈哈哈", 3);
        // 超长青标题截断到 8 个；空白与标点剔除后再切 gram
        repository.similarByTitle("一二三四五六七八九十", 3);
        repository.similarByTitle("如何 报销，差旅费！", 3);

        ArgumentCaptor<List<String>> captor = ArgumentCaptor.forClass(List.class);
        verify(mapper, org.mockito.Mockito.times(3)).similarByTitle(captor.capture(), eq(3));
        List<List<String>> all = captor.getAllValues();
        assertEquals(List.of("哈哈"), all.get(0), "重复 gram 去重");
        assertEquals(8, all.get(1).size(), "gram 上限 8：" + all.get(1));
        assertEquals(List.of("如何", "何报", "报销", "销差", "差旅", "旅费"), all.get(2),
                "空白标点剔除后按净文本切 gram：" + all.get(2));
    }

    @Test
    void similarByTitle_净长不足2字_空列表不打库() {
        assertEquals(List.of(), repository.similarByTitle("报", 5));
        assertEquals(List.of(), repository.similarByTitle("！", 5));
        assertEquals(List.of(), repository.similarByTitle(null, 5));
        assertEquals(List.of(), repository.similarByTitle("  ", 5));
        verifyNoInteractions(mapper);
    }

    @Test
    @SuppressWarnings("unchecked")
    void page_pageSize封顶100_转换后total透传() {
        when(mapper.page(any(Page.class), any(), any(), any(), any(), any())).thenAnswer(inv -> {
            Page<QaQuestionPO> p = inv.getArgument(0);
            p.setRecords(List.of(samplePO()));
            p.setTotal(57L);
            return p;
        });

        PageResult<QaQuestion> result = repository.page("latest", null, null, null, null, 1, 500);

        assertEquals(57L, result.getTotal());
        assertEquals(1, result.getRows().size());
        assertEquals("如何报销差旅费", result.getRows().get(0).getTitle());
        ArgumentCaptor<Page<QaQuestionPO>> captor = ArgumentCaptor.forClass(Page.class);
        verify(mapper).page(captor.capture(), eq("latest"), isNull(), isNull(), isNull(), isNull());
        assertEquals(100L, captor.getValue().getSize(), "pageSize 必须 Math.min(pageSize,100) 封顶");
        assertEquals(1L, captor.getValue().getCurrent());
    }

    @Test
    @SuppressWarnings("unchecked")
    void page_status透传mapper_XML动态条件真过滤() {
        when(mapper.page(any(Page.class), any(), any(), any(), any(), any())).thenAnswer(inv -> {
            Page<QaQuestionPO> p = inv.getArgument(0);
            p.setRecords(List.of());
            p.setTotal(0L);
            return p;
        });

        PageResult<QaQuestion> result = repository.page("latest", null, null, null, "resolved", 1, 10);

        assertEquals(0L, result.getTotal());
        verify(mapper).page(any(Page.class), eq("latest"), isNull(), isNull(), isNull(), eq("resolved"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void incrLikeCount_原子自增SET表达式_带del_flag守卫() {
        when(mapper.update(isNull(), any(LambdaUpdateWrapper.class))).thenReturn(1);

        int rows = repository.incrLikeCount(101L, -1);

        assertEquals(1, rows);
        ArgumentCaptor<LambdaUpdateWrapper<QaQuestionPO>> captor = ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(mapper).update(isNull(), captor.capture());
        String sqlSet = captor.getValue().getSqlSet();
        assertTrue(sqlSet.contains("like_count = like_count +"), "原子自增而非读改写：" + sqlSet);
        assertTrue(captor.getValue().getSqlSegment().contains("del_flag ="), "只更新未删除行");
        assertTrue(captor.getValue().getParamNameValuePairs().containsValue(-1), "delta 参数化透传");
    }
}
