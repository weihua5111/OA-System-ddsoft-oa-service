package org.flowengine.hr.application.talent.vo;

import org.flowengine.hr.domain.talent.entity.HrJobPosting;
import org.flowengine.hr.domain.talent.entity.HrOffer;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * 20261117-chenweihua：B3-T5 薪资字段级掩码 VO + 契约 null 归一钉死（R49）：
 * 无 SALARY_VIEW → salary/salaryMin/salaryMax null（禁改原实体）；持码明文；
 * offer processInstanceId/levelId/entryDate/expireDate DB null → 空串（string 契约同型归一）。
 */
@Tag("dev")
class HrSalaryMaskVoTest {

    private HrOffer offer() {
        HrOffer o = new HrOffer();
        o.setId(1L);
        o.setCandidateId(10L);
        o.setPostingId(20L);
        o.setPostId(30L);
        o.setLevelId(null);
        o.setSalary(new BigDecimal("12000"));
        o.setEntryDate(null);
        o.setExpireDate(null);
        o.setStatus("sent");
        o.setProcessInstanceId(null);
        o.setRevision(0);
        return o;
    }

    @Test
    void offer_无SALARY_VIEW_薪资null_原实体不变() {
        HrOffer o = offer();
        HrOfferVo vo = HrOfferVo.from(o, false);
        assertNull(vo.getSalary(), "无持码薪资置 null");
        assertEquals(new BigDecimal("12000"), o.getSalary(), "禁改原实体缓存值");
    }

    @Test
    void offer_持SALARY_VIEW_薪资明文() {
        HrOfferVo vo = HrOfferVo.from(offer(), true);
        assertEquals(new BigDecimal("12000"), vo.getSalary());
    }

    @Test
    void offer_null契约字段归一空串() {
        HrOfferVo vo = HrOfferVo.from(offer(), true);
        assertEquals("", vo.getProcessInstanceId());
        assertEquals("", vo.getLevelId());
        assertEquals("", vo.getEntryDate());
        assertEquals("", vo.getExpireDate());
    }

    @Test
    void offer_非空日期_出参yyyy_MM_dd() {
        HrOffer o = offer();
        o.setEntryDate(LocalDate.of(2026, 12, 1));
        o.setExpireDate(LocalDate.of(2026, 11, 30));
        o.setLevelId(40L);
        o.setProcessInstanceId("PI-1");
        HrOfferVo vo = HrOfferVo.from(o, true);
        assertEquals("2026-12-01", vo.getEntryDate());
        assertEquals("2026-11-30", vo.getExpireDate());
        assertEquals("40", vo.getLevelId());
        assertEquals("PI-1", vo.getProcessInstanceId());
    }

    @Test
    void jobPosting_无SALARY_VIEW_区间null_原实体不变() {
        HrJobPosting p = new HrJobPosting();
        p.setId(20L);
        p.setSalaryMin(new BigDecimal("8000"));
        p.setSalaryMax(new BigDecimal("15000"));
        HrJobPostingVo vo = HrJobPostingVo.from(p, false);
        assertNull(vo.getSalaryMin());
        assertNull(vo.getSalaryMax());
        assertEquals(new BigDecimal("8000"), p.getSalaryMin(), "禁改原实体");
    }

    @Test
    void jobPosting_持SALARY_VIEW_区间明文() {
        HrJobPosting p = new HrJobPosting();
        p.setSalaryMin(new BigDecimal("8000"));
        p.setSalaryMax(new BigDecimal("15000"));
        HrJobPostingVo vo = HrJobPostingVo.from(p, true);
        assertEquals(new BigDecimal("8000"), vo.getSalaryMin());
        assertEquals(new BigDecimal("15000"), vo.getSalaryMax());
    }
}