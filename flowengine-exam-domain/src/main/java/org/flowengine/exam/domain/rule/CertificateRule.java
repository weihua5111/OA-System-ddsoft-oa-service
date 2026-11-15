package org.flowengine.exam.domain.rule;

import com.fasterxml.jackson.databind.JsonNode;

/**
 * 证书规则（复刻前端 demo/logic/certificate.ts）。
 * <p>
 * 编号 CERT-{考试码}-{4位序号}-{校验位}，校验位 = 字符码加权和 mod 36；篡改任一字符即失败。
 * 颁发条件：及格 + 已公布(含改判) + 绑定模板 + 非违纪。
 */
public final class CertificateRule {

    private CertificateRule() {
    }

    private static final String ALPHABET = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZ";

    private static char checkChar(String payload) {
        int sum = 0;
        for (int i = 0; i < payload.length(); i++) {
            sum += payload.charAt(i) * (i + 1);
        }
        return ALPHABET.charAt(sum % 36);
    }

    public static String generateCertNo(String examCode, int seq) {
        String payload = "CERT-" + examCode + "-" + String.format("%04d", seq);
        return payload + "-" + checkChar(payload);
    }

    public static boolean validateCertNo(String certNo) {
        if (certNo == null || !certNo.matches("^CERT-([A-Z0-9]+)-(\\d{4})-([0-9A-Z])$")) {
            return false;
        }
        String payload = certNo.substring(0, certNo.length() - 2);
        return checkChar(payload) == certNo.charAt(certNo.length() - 1);
    }

    /** 颁发条件 */
    public static boolean shouldIssue(JsonNode score, JsonNode exam) {
        boolean passed = score.path("passed").asBoolean(false);
        boolean dq = score.path("disqualified").asBoolean(false);
        String status = score.path("status").asText("");
        boolean published = status.equals("published") || status.equals("adjusted");
        boolean hasTemplate = !exam.path("certTemplateId").asText("").isEmpty();
        return passed && !dq && published && hasTemplate;
    }

    /** 正文占位符替换 */
    public static String renderBody(String body, String name, String exam, double score, String date) {
        return body.replace("{name}", name)
                .replace("{exam}", exam)
                .replace("{score}", formatScore(score))
                .replace("{date}", date);
    }

    /** 整数分不带小数点，非整数分保留小数（避免 (int) 截断丢精度） */
    private static String formatScore(double score) {
        if (score == Math.rint(score)) {
            return String.valueOf((long) score);
        }
        return String.valueOf(score);
    }
}