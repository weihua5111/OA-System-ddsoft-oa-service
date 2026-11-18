package org.flowengine.hr.domain.repository.impl;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.config.GlobalConfig;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.core.toolkit.GlobalConfigUtils;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.flowengine.hr.domain.talent.entity.HrTrainingEnrollment;
import org.flowengine.infrastructure.hr.mapper.HrTrainingEnrollmentMapper;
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
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 20261117-chenweihua：B3-T6 培训报名仓储行为级钉死（T2 Minor-5）。
 * updateById 显式乐观锁 WHERE revision=? AND del_flag='0' + SET revision+1，mapper 返 0 仓储透传 0
 * （调用方据此报版本冲突，不得静默吞）；id/revision 缺失直接 0 行不打库。
 * selectByPlanId/selectByUserId 是三键防重与名额计数的取数前提（应用层据此排除 cancelled），
 * 钉死 plan_id/user_id + del_flag 过滤与 create_time DESC,id DESC 排序。
 * 照 B2 HrSalaryProfileVersionRepositoryImplTest 先例灌 TableInfo + 捕获 wrapper 断言渲染 SQL。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
class HrTrainingEnrollmentRepositoryImplTest {

    @Mock private HrTrainingEnrollmentMapper mapper;

    @InjectMocks private HrTrainingEnrollmentRepositoryImpl repository;

    @BeforeAll
    static void initTableInfo() {
        MybatisConfiguration configuration = new MybatisConfiguration();
        configuration.setMapUnderscoreToCamelCase(true);
        GlobalConfigUtils.setGlobalConfig(configuration, GlobalConfigUtils.defaults());
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(configuration, "");
        assistant.setCurrentNamespace(HrTrainingEnrollment.class.getName());
        TableInfoHelper.initTableInfo(assistant, HrTrainingEnrollment.class);
    }

    private HrTrainingEnrollment entity(Long id, Integer revision) {
        HrTrainingEnrollment e = new HrTrainingEnrollment();
        e.setId(id);
        e.setRevision(revision);
        e.setPlanId(100L);
        e.setCourseId(200L);
        e.setUserId(1001L);
        e.setStatus("cancelled");
        e.setUpdateBy("9001");
        return e;
    }

    @Test
    @SuppressWarnings("unchecked")
    void updateById_显式乐观锁_WHERE旧revision与del_flag_SET递增一() {
        when(mapper.update(isNull(), any(LambdaUpdateWrapper.class))).thenReturn(1);

        assertEquals(1, repository.updateById(entity(55L, 4)));

        ArgumentCaptor<LambdaUpdateWrapper<HrTrainingEnrollment>> captor =
                ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(mapper).update(isNull(), captor.capture());
        LambdaUpdateWrapper<HrTrainingEnrollment> wrapper = captor.getValue();
        String where = wrapper.getSqlSegment();
        assertTrue(where.contains("revision ="), "WHERE 钉旧版本：" + where);
        assertTrue(where.contains("del_flag ="), "WHERE 带逻辑删守卫：" + where);
        assertTrue(where.contains("id ="), "WHERE 按主键：" + where);
        assertTrue(wrapper.getSqlSet().contains("revision="), "SET 递增版本：" + wrapper.getSqlSet());
        Collection<Object> params = wrapper.getParamNameValuePairs().values();
        assertTrue(params.contains(4), "WHERE 旧 revision=4");
        assertTrue(params.contains(5), "SET 新 revision=5");
        assertTrue(params.contains("0"), "del_flag='0' 只改未删除行");
        assertTrue(params.contains("9001"), "update_by 透传");
        assertTrue(params.contains("cancelled"), "status 整行更新透传");
    }

    @Test
    @SuppressWarnings("unchecked")
    void updateById_mapper返0_仓储透传0不吞冲突() {
        when(mapper.update(isNull(), any(LambdaUpdateWrapper.class))).thenReturn(0);
        assertEquals(0, repository.updateById(entity(55L, 4)));
    }

    @Test
    void updateById_id或revision缺失_直接0行不打库() {
        assertEquals(0, repository.updateById(null));
        assertEquals(0, repository.updateById(entity(null, 4)));
        assertEquals(0, repository.updateById(entity(55L, null)));
        verifyNoInteractions(mapper);
    }

    @Test
    @SuppressWarnings("unchecked")
    void selectByPlanId_防重取数_planId加del_flag_排序钉死() {
        when(mapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of());

        repository.selectByPlanId(100L);

        ArgumentCaptor<LambdaQueryWrapper<HrTrainingEnrollment>> captor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(mapper).selectList(captor.capture());
        String sql = captor.getValue().getSqlSegment();
        assertTrue(sql.contains("plan_id ="), "按计划取报名（三键防重/名额取数前提）：" + sql);
        assertTrue(sql.contains("del_flag ="), "必须带逻辑删过滤：" + sql);
        assertTrue(sql.contains("ORDER BY create_time DESC,id DESC"), "排序钉死：" + sql);
        Collection<Object> params = captor.getValue().getParamNameValuePairs().values();
        assertTrue(params.contains(100L), "plan_id 参数透传");
        assertTrue(params.contains("0"), "del_flag='0'");
    }

    @Test
    void selectByPlanId_null_短路空列表不打库() {
        assertEquals(List.of(), repository.selectByPlanId(null));
        verifyNoInteractions(mapper);
    }

    @Test
    @SuppressWarnings("unchecked")
    void selectByUserId_学分聚合取数_userId加del_flag() {
        when(mapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of());

        repository.selectByUserId(1001L);

        ArgumentCaptor<LambdaQueryWrapper<HrTrainingEnrollment>> captor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(mapper).selectList(captor.capture());
        String sql = captor.getValue().getSqlSegment();
        assertTrue(sql.contains("user_id ="), "按员工取报名（creditsSum 聚合取数前提）：" + sql);
        assertTrue(sql.contains("del_flag ="), "必须带逻辑删过滤：" + sql);
        assertTrue(captor.getValue().getParamNameValuePairs().values().contains(1001L), "user_id 参数透传");
    }

    @Test
    void selectByUserId_null_短路空列表不打库() {
        assertEquals(List.of(), repository.selectByUserId(null));
        verifyNoInteractions(mapper);
    }
}