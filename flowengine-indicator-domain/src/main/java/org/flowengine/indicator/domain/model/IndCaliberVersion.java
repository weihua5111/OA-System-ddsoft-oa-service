package org.flowengine.indicator.domain.model;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 口径版本记录（契约 CaliberVersion）。按生效期复现历史口径，变更留痕只增不改。
 */
@Data
@Schema(description = "口径版本记录")
public class IndCaliberVersion {

    private String version;

    private String effectiveFrom;

    /** 空串表示长期有效 */
    private String effectiveTo;

    private String note;

    private String operator;

    // ==================== 领域规则 ====================

    /** 口径版本号格式 v{major}.{minor} */
    private static final Pattern VERSION_PATTERN = Pattern.compile("^v(\\d+)\\.(\\d+)$");

    /**
     * 版本号递增：v1.N → v1.(N+1)；无历史或格式不符从 v1.0 起。
     * 原先写在 IndicatorWriteService.nextVersion，属口径版本的纯规则，收进版本记录实体。
     */
    public static String nextVersion(String latest) {
        if (latest == null || latest.isBlank()) {
            return "v1.0";
        }
        Matcher m = VERSION_PATTERN.matcher(latest.trim());
        if (!m.matches()) {
            return "v1.0";
        }
        return "v" + m.group(1) + "." + (Integer.parseInt(m.group(2)) + 1);
    }
}