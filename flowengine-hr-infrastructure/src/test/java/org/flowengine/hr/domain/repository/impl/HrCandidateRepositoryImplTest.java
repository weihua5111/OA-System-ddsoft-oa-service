package org.flowengine.hr.domain.repository.impl;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.config.GlobalConfig;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.core.toolkit.GlobalConfigUtils;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.flowengine.hr.domain.talent.entity.HrCandidate;
import org.flowengine.hr.domain.talent.entity.HrInterview;
import org.flowengine.infrastructure.hr.mapper.HrCandidateMapper;
import org.flowengine.infrastructure.hr.mapper.HrInterviewMapper;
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
 * 20261117-chenweihua：B3-T6 候选人仓储 selectByPostingId 两步查询行为级钉死（T2 Minor-5）。
 * 候选人表无 posting_id 列，借 HrInterviewMapper 两步：①面试按 posting_id+del_flag 取 candidate_id
 * 并 distinct 裁剪（一人多轮去重）②候选人 IN candidateIds+del_flag。空集短路不查候选人、null 零交互。
 * 照 B2 HrSalaryProfileVersionRepositoryImplTest 先例：@BeforeAll 灌 TableInfo（lambda 缓存坑），
 * mock Mapper 捕获 wrapper 断言真实渲染 SQL 条件与参数。删 distinct/漏 del_flag/空集不短路本类必红。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
class HrCandidateRepositoryImplTest {

    @Mock private HrCandidateMapper mapper;
    @Mock private HrInterviewMapper interviewMapper;

    @InjectMocks private HrCandidateRepositoryImpl repository;

    @BeforeAll
    static void initTableInfo() {
        MybatisConfiguration configuration = new MybatisConfiguration();
        configuration.setMapUnderscoreToCamelCase(true);
        GlobalConfigUtils.setGlobalConfig(configuration, GlobalConfigUtils.defaults());
        MapperBuilderAssistant interviewAssistant = new MapperBuilderAssistant(configuration, "");
        interviewAssistant.setCurrentNamespace(HrInterview.class.getName());
        TableInfoHelper.initTableInfo(interviewAssistant, HrInterview.class);
        MapperBuilderAssistant candidateAssistant = new MapperBuilderAssistant(configuration, "");
        candidateAssistant.setCurrentNamespace(HrCandidate.class.getName());
        TableInfoHelper.initTableInfo(candidateAssistant, HrCandidate.class);
    }

    private HrInterview interview(Long candidateId) {
        HrInterview i = new HrInterview();
        i.setCandidateId(candidateId);
        i.setPostingId(20L);
        return i;
    }

    private HrCandidate candidate(Long id) {
        HrCandidate c = new HrCandidate();
        c.setId(id);
        return c;
    }

    @Test
    @SuppressWarnings("unchecked")
    void selectByPostingId_两步查询_distinct裁剪_candidateIN加del_flag() {
        // 一人多轮面试：candidateId 10/10/20 → distinct 裁剪为 10/20
        when(interviewMapper.selectList(any(LambdaQueryWrapper.class)))
                .thenReturn(List.of(interview(10L), interview(10L), interview(20L)));
        when(mapper.selectList(any(LambdaQueryWrapper.class)))
                .thenReturn(List.of(candidate(10L), candidate(20L)));

        List<HrCandidate> result = repository.selectByPostingId(20L);
        assertEquals(2, result.size());

        // 第一步：面试 wrapper 只取 candidate_id 列，按 posting_id + del_flag 过滤
        ArgumentCaptor<LambdaQueryWrapper<HrInterview>> interviewCap =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(interviewMapper).selectList(interviewCap.capture());
        LambdaQueryWrapper<HrInterview> iw = interviewCap.getValue();
        assertTrue(iw.getSqlSelect().contains("candidate_id"), "只取 candidate_id 列：" + iw.getSqlSelect());
        assertTrue(iw.getSqlSegment().contains("posting_id ="), "按职位过滤：" + iw.getSqlSegment());
        assertTrue(iw.getSqlSegment().contains("del_flag ="), "面试须带逻辑删过滤：" + iw.getSqlSegment());
        assertTrue(iw.getParamNameValuePairs().values().contains(20L), "posting_id 参数透传");
        assertTrue(iw.getParamNameValuePairs().values().contains("0"), "del_flag='0'");

        // 第二步：候选人 IN distinct 后的 candidateIds + del_flag（distinct 去重防重复行）
        ArgumentCaptor<LambdaQueryWrapper<HrCandidate>> candidateCap =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(mapper).selectList(candidateCap.capture());
        LambdaQueryWrapper<HrCandidate> cw = candidateCap.getValue();
        assertTrue(cw.getSqlSegment().contains("id IN"), "候选人 IN candidateIds：" + cw.getSqlSegment());
        assertTrue(cw.getSqlSegment().contains("del_flag ="), "候选人须带逻辑删过滤：" + cw.getSqlSegment());
        Collection<Object> params = cw.getParamNameValuePairs().values();
        assertTrue(params.contains(10L), "IN 含 candidateId 10");
        assertTrue(params.contains(20L), "IN 含 candidateId 20");
        assertTrue(params.contains("0"), "del_flag='0'");
        // distinct 生效：10 重复被裁剪，IN 参数恰 2 个 + del_flag 1 个 = 3（未去重则为 4）
        assertEquals(3, params.size(), "distinct 裁剪重复 candidateId，IN 参数恰 2 个");
    }

    @Test
    @SuppressWarnings("unchecked")
    void selectByPostingId_面试空集_短路不查候选人() {
        when(interviewMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of());
        assertEquals(List.of(), repository.selectByPostingId(20L));
        verifyNoInteractions(mapper);
    }

    @Test
    void selectByPostingId_null_短路零交互() {
        assertEquals(List.of(), repository.selectByPostingId(null));
        verifyNoInteractions(mapper);
        verifyNoInteractions(interviewMapper);
    }
}