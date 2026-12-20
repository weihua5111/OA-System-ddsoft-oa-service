package org.flowengine.asset.domain.service;

import org.flowengine.asset.domain.model.entity.CodeSegment;
import org.flowengine.common.core.exception.ServiceException;

import java.math.BigDecimal;
import java.util.List;

/**
 * 号段边界判定。20261219-chenweihua：上限与重试次数留在领域层，
 * 仓储只负责原子推进，避免「成功但悄悄截断」的沉默逻辑错误。
 */
public final class CodeSeqPolicy {

    /** 3 次覆盖一次并发插入窗口：一个事务插入成功，其余事务在唯一索引冲突后重试即可拿到号段行 */
    public static final int MAX_RETRIES = 3;

    private CodeSeqPolicy() {
    }

    public static long maxValue(int width) {
        if (width < 1 || width > 18) {
            throw new ServiceException("[ASSET_001] 流水段位数必须在 1~18 之间");
        }
        return BigDecimal.TEN.pow(width).longValueExact() - 1L;
    }

    public static long startValue(CodeSegment segment) {
        return segment.getStart() == null || segment.getStart() < 1 ? 1L : segment.getStart();
    }

    public static long firstSeq(List<CodeSegment> segments) {
        return segments.stream()
                .filter(s -> "seq".equals(s.getType()))
                .mapToLong(CodeSeqPolicy::startValue)
                .findFirst()
                .orElse(1L);
    }

    public static void assertNotExhausted(long next, long maxValue) {
        if (next > maxValue) {
            throw new ServiceException("[ASSET_008] 编码号段已耗尽，请扩大流水段位数或切换复位维度");
        }
    }
}
