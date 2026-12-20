package org.flowengine.asset.domain.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowengine.asset.domain.enums.CodeSegmentType;
import org.flowengine.asset.domain.model.entity.CodeSegment;
import org.flowengine.common.core.exception.ServiceException;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * 编码段拼接。20261219-chenweihua：纯内存计算，不接触号段表，
 * 预览不访问号段表，因此不占号；并发生成时只有 seq 段来自数据库原子预占。
 */
public final class CodeRuleEngine {

    /** 无规则记录时的默认视图：年月 + 6 位流水，规则未落库也能预览 */
    public static final String DEFAULT_SEGMENTS =
            "[{\"type\":\"yearmonth\"},{\"type\":\"separator\",\"value\":\"-\"},"
                    + "{\"type\":\"seq\",\"width\":6,\"resetScope\":\"global\",\"start\":1}]";

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final DateTimeFormatter YEAR = DateTimeFormatter.ofPattern("yyyy");
    private static final DateTimeFormatter YEAR_MONTH = DateTimeFormatter.ofPattern("yyyyMM");

    private CodeRuleEngine() {
    }

    public static List<CodeSegment> parse(String segmentsJson) {
        String json = segmentsJson == null || segmentsJson.isBlank() ? DEFAULT_SEGMENTS : segmentsJson;
        final List<CodeSegment> segments;
        try {
            segments = MAPPER.readValue(json, new TypeReference<List<CodeSegment>>() { });
        } catch (Exception e) {
            throw new ServiceException("[ASSET_001] 编码规则段序列不是合法 JSON");
        }
        if (segments == null || segments.isEmpty()) {
            throw new ServiceException("[ASSET_001] 编码规则至少需要一段");
        }
        for (CodeSegment segment : segments) {
            if (!CodeSegmentType.isValid(segment.getType())) {
                throw new ServiceException("[ASSET_001] 编码规则存在未知段类型：" + segment.getType());
            }
            if (CodeSegmentType.SEQ.code.equals(segment.getType())
                    && (segment.getWidth() == null || segment.getWidth() < 1 || segment.getWidth() > 18)) {
                throw new ServiceException("[ASSET_001] 流水段位数必须在 1~18 之间");
            }
        }
        return segments;
    }

    public static String preview(String segmentsJson, String categoryCode, String orgCode,
                                 String locationCode, LocalDate now) {
        List<CodeSegment> segments = parse(segmentsJson);
        long start = segments.stream()
                .filter(s -> CodeSegmentType.SEQ.code.equals(s.getType()) && s.getStart() != null)
                .mapToLong(CodeSegment::getStart)
                .findFirst()
                .orElse(1L);
        return render(segments, categoryCode, orgCode, locationCode, start, now);
    }

    public static String render(List<CodeSegment> segments, String categoryCode, String orgCode,
                                String locationCode, long seq, LocalDate now) {
        StringBuilder builder = new StringBuilder();
        for (CodeSegment segment : segments) {
            String type = segment.getType();
            if (CodeSegmentType.CONSTANT.code.equals(type) || CodeSegmentType.SEPARATOR.code.equals(type)) {
                builder.append(segment.getValue() == null ? "" : segment.getValue());
            } else if (CodeSegmentType.CATEGORY_CODE.code.equals(type)) {
                builder.append(emptyIfNull(categoryCode));
            } else if (CodeSegmentType.ORG_CODE.code.equals(type)) {
                builder.append(emptyIfNull(orgCode));
            } else if (CodeSegmentType.LOCATION_CODE.code.equals(type)) {
                builder.append(emptyIfNull(locationCode));
            } else if (CodeSegmentType.YEAR.code.equals(type)) {
                builder.append(now.format(YEAR));
            } else if (CodeSegmentType.YEAR_MONTH.code.equals(type)) {
                builder.append(now.format(YEAR_MONTH));
            } else if (CodeSegmentType.SEQ.code.equals(type)) {
                int width = segment.getWidth() == null ? 6 : segment.getWidth();
                builder.append(String.format("%0" + width + "d", seq));
            }
        }
        return builder.toString();
    }

    public static String scopeKey(long ruleId, List<CodeSegment> segments, String categoryCode,
                                  String orgCode, String locationCode, LocalDate now) {
        StringBuilder key = new StringBuilder(String.valueOf(ruleId));
        for (CodeSegment segment : segments) {
            if (!CodeSegmentType.SEQ.code.equals(segment.getType())) {
                continue;
            }
            String scope = segment.getResetScope() == null ? "global" : segment.getResetScope();
            switch (scope) {
                case "category" -> key.append('|').append(emptyIfNull(categoryCode));
                case "org" -> key.append('|').append(emptyIfNull(orgCode));
                case "category_year" -> key.append('|').append(emptyIfNull(categoryCode))
                        .append('|').append(now.format(YEAR));
                case "location" -> key.append('|').append(emptyIfNull(locationCode));
                default -> {
                    // global 只按规则维度复位；不追加任何维度，保证跨月继续递增
                }
            }
        }
        return key.toString();
    }

    /** 序列化段序列；领域层只依赖 Jackson 数据绑定，不引入 shared-json 工具模块 */
    public static String toJson(Object value) {
        try {
            return MAPPER.writeValueAsString(value);
        } catch (Exception e) {
            throw new ServiceException("[ASSET_001] 编码规则序列化失败");
        }
    }

    private static String emptyIfNull(String value) {
        return value == null ? "" : value;
    }
}
