package org.flowengine.audit.application.support;

import lombok.RequiredArgsConstructor;
import org.flowengine.audit.domain.repository.CodeSeqRepository;
import org.springframework.stereotype.Component;

import java.time.LocalDate;

/**
 * 业务编码生成：PREFIX-YYYY-0001（分类为 PREFIX-001）。序列走数据库自增，并发不重复。
 */
@Component
@RequiredArgsConstructor
public class AuditCodeGenerator {

    private final CodeSeqRepository codeSeqRepository;

    public String nextRisk() {
        return dated("RSK");
    }

    public String nextControl() {
        return dated("CTL");
    }

    public String nextCategory() {
        int seq = codeSeqRepository.nextVal("RC", "ALL");
        return String.format("RC-%03d", seq);
    }

    public String nextProcess() {
        return dated("PRC");
    }

    public String nextPolicy() {
        return dated("POL");
    }

    public String nextAuthority() {
        return dated("AM");
    }

    public String nextSodRule() {
        return dated("SOD");
    }

    public String nextBizDomain() {
        int seq = codeSeqRepository.nextVal("BD", "ALL");
        return String.format("BD-%02d", seq);
    }

    public String nextRiskMap() {
        int seq = codeSeqRepository.nextVal("RM", "ALL");
        return String.format("RM-%03d", seq);
    }

    public String nextCsaScheme() {
        return dated("CSA");
    }

    public String nextControlTest() {
        return dated("CT");
    }

    public String nextDef() {
        return dated("DEF");
    }

    public String nextEvr() {
        return dated("EVR");
    }

    public String nextCert() {
        return dated("CERT");
    }

    public String nextExtAcc() {
        return dated("EXT-ACC");
    }

    public String nextExtReq() {
        return dated("EXT-REQ");
    }

    public String nextExtFnd() {
        return dated("EXT-FND");
    }

    private String dated(String prefix) {
        String year = String.valueOf(LocalDate.now().getYear());
        int seq = codeSeqRepository.nextVal(prefix, year);
        return String.format("%s-%s-%04d", prefix, year, seq);
    }
}