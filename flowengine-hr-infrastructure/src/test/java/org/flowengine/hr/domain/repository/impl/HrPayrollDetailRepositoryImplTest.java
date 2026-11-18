package org.flowengine.hr.domain.repository.impl;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.config.GlobalConfig;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.core.toolkit.GlobalConfigUtils;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.flowengine.hr.domain.payroll.entity.HrPayrollDetail;
import org.flowengine.hr.domain.payroll.entity.HrPayrollRun;
import org.flowengine.infrastructure.hr.mapper.HrPayrollDetailMapper;
import org.flowengine.infrastructure.hr.mapper.HrPayrollRunMapper;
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
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 20261117-chenweihua：B2-T3 修复轮 R1（Important-2）薪酬明细仓储行为级单测。
 * 照 B1 口径纯单测无 Spring/无库：灌 TableInfo + mock Mapper 捕获 wrapper 断言渲染结构。
 * 钉死 selectByUserMonth 两步查询（明细表无 month 列，工资条本人查询 T5 消费）：
 * run 侧 month+del_flag='0' 只取 id；detail 侧 user_id+run_id IN+del_flag='0'；
 * 空 runIds 短路不查明细表（防 IN () 空集炸 SQL）。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
class HrPayrollDetailRepositoryImplTest {

    @Mock
    private HrPayrollDetailMapper mapper;

    @Mock
    private HrPayrollRunMapper runMapper;

    @InjectMocks
    private HrPayrollDetailRepositoryImpl repository;

    @BeforeAll
    static void initTableInfo() {
        MybatisConfiguration configuration = new MybatisConfiguration();
        configuration.setMapUnderscoreToCamelCase(true);
        GlobalConfigUtils.setGlobalConfig(configuration, GlobalConfigUtils.defaults());
        // MapperBuilderAssistant 的 namespace 一次性，两个实体各起一个 assistant
        MapperBuilderAssistant runAssistant = new MapperBuilderAssistant(configuration, "");
        runAssistant.setCurrentNamespace(HrPayrollRun.class.getName());
        TableInfoHelper.initTableInfo(runAssistant, HrPayrollRun.class);
        MapperBuilderAssistant detailAssistant = new MapperBuilderAssistant(configuration, "");
        detailAssistant.setCurrentNamespace(HrPayrollDetail.class.getName());
        TableInfoHelper.initTableInfo(detailAssistant, HrPayrollDetail.class);
    }

    private HrPayrollRun run(Long id) {
        HrPayrollRun run = new HrPayrollRun();
        run.setId(id);
        return run;
    }

    @Test
    @SuppressWarnings("unchecked")
    void selectByUserMonth_两步_run侧month与del_flag_detail侧IN与del_flag() {
        when(runMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of(run(11L), run(12L)));
        HrPayrollDetail detail = new HrPayrollDetail();
        detail.setId(900L);
        when(mapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of(detail));

        List<HrPayrollDetail> result = repository.selectByUserMonth(7L, "2026-10");

        assertEquals(List.of(detail), result, "明细结果原样透传");

        // 第一步 run 侧：只取 id 列，month 等值 + del_flag='0'
        ArgumentCaptor<LambdaQueryWrapper<HrPayrollRun>> runCaptor = ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(runMapper).selectList(runCaptor.capture());
        LambdaQueryWrapper<HrPayrollRun> runWrapper = runCaptor.getValue();
        assertEquals("id", runWrapper.getSqlSelect(), "run 侧只取 id 列（month→runIds 桥接）");
        String runSql = runWrapper.getSqlSegment();
        assertTrue(runSql.contains("month ="), "run 侧按月份等值：" + runSql);
        assertTrue(runSql.contains("del_flag ="), "run 侧必须带逻辑删过滤：" + runSql);
        Collection<Object> runParams = runWrapper.getParamNameValuePairs().values();
        assertTrue(runParams.contains("2026-10"), "month 参数透传");
        assertTrue(runParams.contains("0"), "run 侧 del_flag='0'");

        // 第二步 detail 侧：本人 + run_id IN + del_flag='0'
        ArgumentCaptor<LambdaQueryWrapper<HrPayrollDetail>> detailCaptor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(mapper).selectList(detailCaptor.capture());
        LambdaQueryWrapper<HrPayrollDetail> detailWrapper = detailCaptor.getValue();
        String detailSql = detailWrapper.getSqlSegment();
        assertTrue(detailSql.contains("user_id ="), "detail 侧限定本人：" + detailSql);
        assertTrue(detailSql.contains("run_id IN"), "detail 侧按 runIds IN 桥接：" + detailSql);
        assertTrue(detailSql.contains("del_flag ="), "detail 侧必须带逻辑删过滤：" + detailSql);
        assertEquals(4, detailSql.split("MPGENVAL", -1).length - 1,
                "WHERE 恰 4 个占位：1 user_id + 2 runIds + 1 del_flag：" + detailSql);
        Collection<Object> detailParams = detailWrapper.getParamNameValuePairs().values();
        assertTrue(detailParams.contains(7L), "user_id 参数透传");
        assertTrue(detailParams.contains(11L), "runIds 含第一步查得的 11");
        assertTrue(detailParams.contains(12L), "runIds 含第一步查得的 12");
        assertTrue(detailParams.contains("0"), "detail 侧 del_flag='0'");
    }

    @Test
    @SuppressWarnings("unchecked")
    void selectByUserMonth_空runIds_短路不查明细() {
        when(runMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of());

        assertEquals(List.of(), repository.selectByUserMonth(7L, "2026-10"));
        verifyNoInteractions(mapper);
    }

    @Test
    void selectByUserMonth_userId为null或month空白_短路不打库() {
        assertEquals(List.of(), repository.selectByUserMonth(null, "2026-10"));
        assertEquals(List.of(), repository.selectByUserMonth(7L, null));
        assertEquals(List.of(), repository.selectByUserMonth(7L, " "));
        verifyNoInteractions(mapper, runMapper);
    }

    @Test
    @SuppressWarnings("unchecked")
    void selectByUser_全月份_本人加del_flag_不查run表() {
        // B4-T2：mine month 空=全部月份——明细表直查本人（无 month 条件无需 run 桥接），
        // draft/孤儿排除由应用层按 run 状态过滤（myPayslips 既有口径）
        HrPayrollDetail detail = new HrPayrollDetail();
        detail.setId(900L);
        when(mapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of(detail));

        List<HrPayrollDetail> result = repository.selectByUser(7L);

        assertEquals(List.of(detail), result, "明细结果原样透传");
        verifyNoInteractions(runMapper);
        ArgumentCaptor<LambdaQueryWrapper<HrPayrollDetail>> captor = ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(mapper).selectList(captor.capture());
        LambdaQueryWrapper<HrPayrollDetail> wrapper = captor.getValue();
        String sql = wrapper.getSqlSegment();
        assertTrue(sql.contains("user_id ="), "限定本人：" + sql);
        assertTrue(sql.contains("del_flag ="), "必须带逻辑删过滤：" + sql);
        assertTrue(sql.contains("ORDER BY"), "run_id 倒序+id 升序稳定排序：" + sql);
        assertEquals(2, sql.split("MPGENVAL", -1).length - 1,
                "WHERE 恰 2 个占位：1 user_id + 1 del_flag：" + sql);
        Collection<Object> params = wrapper.getParamNameValuePairs().values();
        assertTrue(params.contains(7L), "user_id 参数透传");
        assertTrue(params.contains("0"), "del_flag='0'");
    }

    @Test
    void selectByUser_userId为null_短路不打库() {
        assertEquals(List.of(), repository.selectByUser(null));
        verifyNoInteractions(mapper, runMapper);
    }
}
