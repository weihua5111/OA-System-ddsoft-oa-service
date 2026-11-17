package org.flowengine.hr.application.talent.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.hr.application.talent.query.HrCandidateQuery;
import org.flowengine.hr.application.talent.service.impl.HrCandidateApplicationServiceImpl;
import org.flowengine.hr.application.talent.vo.HrCandidateVo;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.core.repository.HrBlacklistRepository;
import org.flowengine.hr.domain.talent.entity.HrCandidate;
import org.flowengine.hr.domain.talent.repository.HrCandidateRepository;
import org.flowengine.hr.domain.talent.repository.HrInterviewRepository;
import org.flowengine.hr.domain.talent.repository.HrOfferRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 20261117-chenweihua：B3-T4 Minor-4 承接（T2 审查 createTime VO 出参断言，照 B2
 * HrPayrollRunApplicationServiceImplTest 先例）——实体公共列 @JsonIgnore，page/detail 出参
 * 若漏回填则前端列表创建时刻恒空，删掉 HrCandidateVo.from 回填行本用例必红。
 * 另钉：createTime 格式化 yyyy-MM-dd HH:mm:ss；talentId 未沉淀 null→空串互映射（T1 COMMENT，
 * 沉淀归 T5）；tags JSON 整块原样透传；revision 出参保留；查询条件透传与页参收敛。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
class HrCandidateApplicationServiceImplTest {

    private static final Long CANDIDATE = 400L;

    @Mock
    private HrCandidateRepository candidateRepository;

    @Mock
    private HrInterviewRepository interviewRepository;

    @Mock
    private HrOfferRepository offerRepository;

    @Mock
    private HrBlacklistRepository blacklistRepository;

    @InjectMocks
    private HrCandidateApplicationServiceImpl service;

    private HrCandidate candidate() {
        HrCandidate candidate = new HrCandidate();
        candidate.setId(CANDIDATE);
        candidate.setName("张三");
        candidate.setPhone("13800000001");
        candidate.setEmail("zhangsan@example.com");
        candidate.setChannel("内推");
        candidate.setTags("[\"高潜\",\"经验丰富\"]");
        candidate.setResumeUrl("");
        candidate.setBlacklistHit(Boolean.FALSE);
        candidate.setRevision(1);
        candidate.setRemark("一面通过");
        candidate.setCreateBy("1001");
        candidate.setCreateTime(LocalDateTime.of(2026, 11, 17, 10, 15, 30));
        return candidate;
    }

    @Test
    void page_VO显式回填createTime_Minor4钉死() {
        when(candidateRepository.selectPage(eq(1), eq(10), any()))
                .thenReturn(PageResult.of(List.of(candidate()), 1L, 1, 10));

        PageResult<HrCandidateVo> page = service.page(1, 10, null);

        HrCandidateVo vo = page.getRows().get(0);
        assertEquals("2026-11-17 10:15:30", vo.getCreateTime(), "createTime 格式化 yyyy-MM-dd HH:mm:ss（漏回填即红）");
        assertEquals("", vo.getTalentId(), "未沉淀 talentId null→空串互映射（沉淀归 T5）");
        assertEquals("[\"高潜\",\"经验丰富\"]", vo.getTags(), "JSON 整块文本原样透传");
        assertEquals(1, vo.getRevision(), "revision 出参保留（照 B1）");
        assertEquals(CANDIDATE, vo.getId());
        assertEquals("张三", vo.getName());
        assertEquals("13800000001", vo.getPhone());
        assertEquals("内推", vo.getChannel());
        assertEquals(Boolean.FALSE, vo.getBlacklistHit());
        assertEquals(1L, page.getTotal());
    }

    @Test
    void detail_已沉淀talentId字符串出参_createTime空安全() {
        HrCandidate candidate = candidate();
        candidate.setTalentId(900L);
        when(candidateRepository.selectById(CANDIDATE)).thenReturn(candidate);

        HrCandidateVo vo = service.detail(CANDIDATE);

        assertEquals("900", vo.getTalentId(), "已沉淀 talentId 字符串出参防前端精度丢失");
        assertEquals("2026-11-17 10:15:30", vo.getCreateTime());

        candidate.setCreateTime(null);
        assertNull(service.detail(CANDIDATE).getCreateTime(), "createTime null 空安全不 NPE（历史脏数据兜底）");
    }

    @Test
    void page_查询条件透传_页参收敛() {
        when(candidateRepository.selectPage(eq(1), eq(500), any()))
                .thenReturn(PageResult.empty(1, 500));
        HrCandidateQuery query = new HrCandidateQuery();
        query.setName("张三");
        query.setPhone("13800000001");
        query.setChannel("猎头");
        query.setTalentId(900L);
        query.setBlacklistHit(Boolean.TRUE);

        service.page(0, 9999, query);

        ArgumentCaptor<HrCandidate> cc = ArgumentCaptor.forClass(HrCandidate.class);
        verify(candidateRepository).selectPage(eq(1), eq(500), cc.capture());
        assertEquals("张三", cc.getValue().getName());
        assertEquals("13800000001", cc.getValue().getPhone());
        assertEquals("猎头", cc.getValue().getChannel());
        assertEquals(900L, cc.getValue().getTalentId());
        assertEquals(Boolean.TRUE, cc.getValue().getBlacklistHit());
    }

    @Test
    void detail_不存在或id空_拒绝() {
        when(candidateRepository.selectById(CANDIDATE)).thenReturn(null);
        assertEquals("候选人不存在或已删除",
                assertThrows(ServiceException.class, () -> service.detail(CANDIDATE)).getMessage());
        assertEquals("候选人 id 不能为空",
                assertThrows(ServiceException.class, () -> service.detail(null)).getMessage());
    }
}
