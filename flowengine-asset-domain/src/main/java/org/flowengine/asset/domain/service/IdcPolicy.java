package org.flowengine.asset.domain.service;

import org.flowengine.common.core.exception.ServiceException;

import java.util.List;

/**
 * IDC U 位分配规则。为什么放领域层：区间不重叠与容量边界是与持久化无关的不变量，
 * 集中声明后应用编排层只负责取数与回写，避免把业务判断散落在仓储实现里。
 */
public final class IdcPolicy {

    private IdcPolicy() {
    }

    /**
     * 判断待占区间与已占区间是否重叠。半开区间端点相等不算重叠，
     * 因此 [1,2] 与 [3,4] 可共存，仅当 startB<=endA 且 startA<=endB 才冲突。
     */
    public static boolean overlaps(int startA, int countA, int startB, int countB) {
        return startB <= startA + countA - 1 && startA <= startB + countB - 1;
    }

    /** 校验区间落在机柜容量内且不与任何已占区间重叠，返回占用后的 U 位总数。 */
    public static int assertAllocatable(int uTotal, int usedU, int start, int count,
                                        List<int[]> occupied) {
        if (start < 1 || count < 1) {
            throw new ServiceException("[ASSET_001] U 位起始与数量必须为正整数");
        }
        if ((long) start + count - 1 > uTotal) {
            throw new ServiceException("[ASSET_006] U 位区间超出机柜容量");
        }
        for (int[] range : occupied) {
            if (overlaps(start, count, range[0], range[1])) {
                throw new ServiceException("[ASSET_009] U 位区间已被占用");
            }
        }
        return usedU + count;
    }

    /** 释放后回退已用 U 位，不允许回退成负数。 */
    public static int release(int usedU, int count) {
        if (count < 1) {
            throw new ServiceException("[ASSET_001] 释放的 U 位数量必须为正整数");
        }
        return Math.max(0, usedU - count);
    }
}
