package org.flowengine.web.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;

/**
 * 伙伴域执行扩展：6 码精确匹配、参数归一化与委派、缺端口快速失败、未知 action 拒绝。
 *
 * <p>对齐 {@link D5ActionExtensionTest} 口径：扩展层只做参数归一化与委派，
 * 权限/幂等/审计由网关闸门与领域端口承担，故此处只断言委派参数与失败语义。
 */
@Tag("local")
class PartnerActionExtensionTest {

    private static final String[] CODES = {
            "partner.info.list", "partner.info.detail", "partner.info.stats",
            "partner.admission.list", "partner.admission.review", "partner.info.status.transit"
    };

    private final PartnerActionPort port = mock(PartnerActionPort.class);

    private static <T> ObjectProvider<T> provider(T target) {
        return new ObjectProvider<T>() {
            @Override
            public T getIfAvailable() {
                return target;
            }
        };
    }

    private PartnerActionExtension extension() {
        return new PartnerActionExtension(provider(port));
    }

    @Test
    void supportsExactlyTheSixPartnerCodes() {
        PartnerActionExtension ext = extension();
        assertEquals(6, CODES.length);
        for (String code : CODES) {
            assertTrue(ext.supports(code), code);
        }
        assertFalse(ext.supports("partner.info.list.extra"));
        assertFalse(ext.supports("partner.info"));
        assertFalse(ext.supports("partner.admission.review.extra"));
        assertFalse(ext.supports("d50101.project.query"));
        assertFalse(ext.supports(""));
        assertFalse(ext.supports(null));
    }

    @Test
    void unknownActionAndMissingPortFailFast() {
        PartnerActionExtension ext = extension();
        IllegalArgumentException unknown = assertThrows(IllegalArgumentException.class,
                () -> ext.execute("unknown.action", Map.of(), "t1", 1L));
        assertTrue(unknown.getMessage().contains("[PARTNER_UNSUPPORTED_ACTION]"));

        PartnerActionExtension noPort = new PartnerActionExtension(provider(null));
        IllegalStateException missing = assertThrows(IllegalStateException.class,
                () -> noPort.execute("partner.info.list", Map.of(), "t1", 1L));
        assertTrue(missing.getMessage().contains("[PARTNER_PORT_UNAVAILABLE]"));
    }

    @Test
    void partnerInfoListNormalizesArgumentsAndDelegates() {
        Map<String, Object> read = Map.of("items", List.of(), "count", 0);
        when(port.listPartners(any(), any(), any(), any(), any(), any(), any(), any(), any(), any(), any()))
                .thenReturn(read);

        PartnerActionExtension ext = extension();
        Map<String, Object> args = new java.util.LinkedHashMap<>();
        args.put("keyword", " 华东 ");
        args.put("status", "qualified");
        args.put("role", "channel");
        args.put("grade", "A");
        args.put("scope", "dept");
        args.put("ownerId", "103");
        args.put("deptId", "104");
        args.put("sort", "createTime");
        args.put("orderDirection", "desc");
        args.put("pageNum", "2");
        args.put("pageSize", "50");
        assertEquals(read, ext.execute("partner.info.list", args, "t1", 1L));
        verify(port).listPartners("华东", "qualified", "channel", "A", "dept",
                103L, 104L, "createTime", "desc", 2, 50);
    }

    @Test
    void partnerInfoDetailAndStatsDelegate() {
        Map<String, Object> detail = Map.of("partner", Map.of("id", 7L));
        Map<String, Object> stats = Map.of("data", Map.of("total", 3));
        when(port.getPartnerDetail(7L)).thenReturn(detail);
        when(port.getPartnerStats("dept")).thenReturn(stats);

        PartnerActionExtension ext = extension();
        assertEquals(detail, ext.execute("partner.info.detail", Map.of("id", "7"), "t1", 1L));
        verify(port).getPartnerDetail(7L);

        assertEquals(stats, ext.execute("partner.info.stats", Map.of("scope", " dept "), "t1", 1L));
        verify(port).getPartnerStats("dept");
    }

    @Test
    void admissionListNormalizesArgumentsAndDelegates() {
        Map<String, Object> read = Map.of("items", List.of(), "count", 0);
        when(port.listAdmissions(any(), any(), any(), any(), any(), any(), any(), any(), any(), any()))
                .thenReturn(read);

        PartnerActionExtension ext = extension();
        Map<String, Object> args = new java.util.LinkedHashMap<>();
        args.put("partnerId", "11");
        args.put("keyword", " 渠道 ");
        args.put("status", "submitted");
        args.put("roleType", "channel");
        args.put("source", "portal");
        args.put("scope", "dept");
        args.put("sort", "submitDate");
        args.put("orderDirection", "asc");
        args.put("pageNum", "1");
        args.put("pageSize", "20");
        ext.execute("partner.admission.list", args, "t1", 1L);
        verify(port).listAdmissions(11L, "渠道", "submitted", "channel", "portal", "dept",
                "submitDate", "asc", 1, 20);
    }

    @Test
    void admissionReviewRequiresApprovedAndOpinionAndPassesRequestKey() {
        when(port.reviewAdmission(eq(9L), eq(Boolean.TRUE), eq("同意准入"), eq("rk-p1")))
                .thenReturn(Map.of("decision", "approved"));

        PartnerActionExtension ext = extension();
        ext.execute("partner.admission.review",
                Map.of("id", "9", "approved", "true", "opinion", "同意准入", "requestKey", "rk-p1"),
                "t1", 1L);
        verify(port).reviewAdmission(9L, Boolean.TRUE, "同意准入", "rk-p1");

        IllegalArgumentException missingOpinion = assertThrows(IllegalArgumentException.class,
                () -> ext.execute("partner.admission.review",
                        Map.of("id", "9", "approved", "true", "requestKey", "rk-p2"), "t1", 1L));
        assertTrue(missingOpinion.getMessage().contains("[PARTNER_PARAM_REQUIRED]"));
        assertTrue(missingOpinion.getMessage().contains("opinion"));

        IllegalArgumentException invalidBool = assertThrows(IllegalArgumentException.class,
                () -> ext.execute("partner.admission.review",
                        Map.of("id", "9", "approved", "yes", "opinion", "同意", "requestKey", "rk-p3"),
                        "t1", 1L));
        assertTrue(invalidBool.getMessage().contains("[PARTNER_PARAM_INVALID]"));
    }

    @Test
    void statusTransitRequiresStatusAndReasonAndPassesRequestKey() {
        when(port.transitPartnerStatus(eq(9L), eq("frozen"), eq("合规冻结"), eq("compliance_frozen"),
                eq("rk-s1")))
                .thenReturn(Map.of("status", "frozen"));

        PartnerActionExtension ext = extension();
        ext.execute("partner.info.status.transit",
                Map.of("id", "9", "status", "frozen", "reason", "合规冻结",
                        "reasonCode", "compliance_frozen", "requestKey", "rk-s1"), "t1", 1L);
        verify(port).transitPartnerStatus(9L, "frozen", "合规冻结", "compliance_frozen", "rk-s1");

        IllegalArgumentException missingReason = assertThrows(IllegalArgumentException.class,
                () -> ext.execute("partner.info.status.transit",
                        Map.of("id", "9", "status", "frozen", "requestKey", "rk-s2"), "t1", 1L));
        assertTrue(missingReason.getMessage().contains("[PARTNER_PARAM_REQUIRED]"));
        assertTrue(missingReason.getMessage().contains("reason"));
    }

    @Test
    void numericParamsRejectNonNumericValues() {
        PartnerActionExtension ext = extension();
        IllegalArgumentException badId = assertThrows(IllegalArgumentException.class,
                () -> ext.execute("partner.info.detail", Map.of("id", "abc"), "t1", 1L));
        assertTrue(badId.getMessage().contains("[PARTNER_PARAM_INVALID]"));

        IllegalArgumentException missingId = assertThrows(IllegalArgumentException.class,
                () -> ext.execute("partner.info.detail", Map.of(), "t1", 1L));
        assertTrue(missingId.getMessage().contains("[PARTNER_PARAM_REQUIRED]"));
        assertTrue(missingId.getMessage().contains("id"));

        IllegalArgumentException badPage = assertThrows(IllegalArgumentException.class,
                () -> ext.execute("partner.info.list", Map.of("pageNum", "two"), "t1", 1L));
        assertTrue(badPage.getMessage().contains("[PARTNER_PARAM_INVALID]"));
    }
}
