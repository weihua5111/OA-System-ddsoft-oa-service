package org.flowengine.reservation.domain.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 单号生成器测试
 * 20261009-audit：回归修复「跳号/重启撞号」缺陷
 * 原实现 seq = seedCount + local：seedCount（当日已有量）每次调用实时查库、
 * local（进程内自增）也持续递增，二者对第一单重复计数——
 * 第一单 seq=0+1=1，第二单 seedCount 已含第一单=1、local=2 → seq=3，跳过 2，
 * 与库里真实存在的 RSV...000003 撞唯一索引（联调实测 queue/ticket 500 复现）。
 *
 * <p>修复后语义：seq = max(当日已有最大序号, 本进程已发出最大序号) + 1。
 * 双 Tag 与项目既有测试一致。
 */
@Tag("dev")
@Tag("local")
class OrderNoGeneratorTest {

    private final OrderNoGenerator generator = new OrderNoGenerator();

    @Test
    @DisplayName("同一进程顺序调用不跳号：seed 逐次与已插入行数一致")
    void sequentialCallsDoNotSkipNumbers() {
        String first = generator.next("RSV", 0L);
        // 修复前返回 ...000003：种子实时查库已含第一单(1) + local(2) = 3，跳过 000002
        String second = generator.next("RSV", 1L);
        assertEquals(suffix(first) + 1, suffix(second),
            "第二单序号应紧接着第一单（不得跳号）");
    }

    @Test
    @DisplayName("重启后以当日最大序号为种子不撞已有单号")
    void restartSeedsFromMaxSeq() {
        // 模拟重启场景：当日最大序号已是 3（对应 order_no 后缀 000003）
        String next = generator.next("RSV", 3L);
        assertEquals(4, suffix(next),
            "重启后应从最大序号 +1 开始（000004），不能回退到 000001/000002/000003");
    }

    @Test
    @DisplayName("种子回退时以进程内已发出序号为准，不重复发号")
    void localHighWaterMarkWinsOverStaleSeed() {
        generator.next("RSV", 0L); // 发 1
        generator.next("RSV", 1L); // 发 2
        // 进程外种子回退（其他实例未提交/删除回滚）时，本进程水位 2 应继续压制
        String third = generator.next("RSV", 1L);
        assertEquals(3, suffix(third), "种子回退不得让本进程重发已用序号");
    }

    @Test
    @DisplayName("跨天重置后从 0 开始（单号带日期段，序号从头计）")
    void resetAcrossDays() {
        String before = generator.next("RSV", 0L);
        String after = resetAndNext(generator, "RSV");
        assertTrue(suffix(after) < suffix(before) || suffix(after) == 1,
            "跨天重置后序号应重新从 1 开始而非继续叠加（单号本身携带日期，不会重号）");
    }

    /** 取单号尾部 6 位序号并转为 long */
    private long suffix(String orderNo) {
        return Long.parseLong(orderNo.substring(orderNo.length() - 6));
    }

    /** 模拟跨天：反射重置内部计数器日期字段 */
    private String resetAndNext(OrderNoGenerator g, String prefix) {
        try {
            var field = OrderNoGenerator.class.getDeclaredField("counterDate");
            field.setAccessible(true);
            field.set(g, LocalDate.now().minusDays(1));
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
        return g.next(prefix, 0L);
    }
}