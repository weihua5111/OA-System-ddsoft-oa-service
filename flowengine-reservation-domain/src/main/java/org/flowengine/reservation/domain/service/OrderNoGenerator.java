package org.flowengine.reservation.domain.service;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 单号生成器（领域服务）。
 * 20261007-chenweihua：单号格式 {@code 前缀 + yyyyMMdd + 6 位序号}，如 {@code RSV20261007000031}。
 *
 * <p><b>为什么不用雪花 ID 直接当单号</b>：单号要被人念出来、写在纸上、在电话里报给客服。
 * 19 位数字念一遍就错，而按日期分段的短单号可以「今天的三十一号」这样沟通。
 *
 * <p><b>唯一性怎么保证</b>：本类只负责「生成一个当日递增的候选号」，
 * 真正的唯一性由 fe_rsv_order 的 uk_rsv_order_no 唯一索引兜底。
 * 多实例部署时各实例的本地计数器会重号，此时插入会被数据库拒绝，
 * 由应用层捕获后重试——这比在本地维护分布式计数器简单得多，且不引入额外中间件。
 * 重试逻辑写在应用层而不是这里：领域服务不该知道数据库会抛什么异常。
 *
 * <p><b>20261009-audit 修复</b>：原实现 {@code seq = seedCount + local}，其中
 * seedCount（当日已有量）每次调用都实时查库、local（进程内自增）也持续递增，
 * 两者对已生成的单子重复计数——同一进程连续两单会跳号（实测：000001 → 000003），
 * 且跳号后撞库内真实存在的序号，PG 事务撞唯一索引即中止（25P02），
 * 应用层 catch 里的补查也会失败。修复为「本进程水位 + 种子取更大者再自增」：
 * {@code seq = max(seedCount, lastIssued) + 1}，无论实时种子如何漂移，
 * 本进程已发出的最大序号始终作为下限，保证进程内严格单调且不撞已生成号。
 */
public class OrderNoGenerator {

    private static final DateTimeFormatter DATE_PART = DateTimeFormatter.ofPattern("yyyyMMdd");

    /**
     * 序号位数。
     * 20261007-chenweihua：6 位即单日 99 万单，远超本项目任何单形态的日峰值；
     * 位数固定而非动态，是为了让单号长度恒定，便于按长度做前端校验与数据库索引定长前缀匹配。
     */
    private static final int SEQ_WIDTH = 6;

    /** 进程内当日已发出的最大序号（水位），跨天自动重置 */
    private final AtomicLong lastIssued = new AtomicLong(0);

    /** 计数器当前所属日期，用于判断是否需要跨天重置 */
    private volatile LocalDate counterDate = LocalDate.now();

    /**
     * 生成下一个单号。
     *
     * @param prefix    单号前缀，取自门户 default_config.noPrefix 或形态默认
     * @param seedCount 当日已有最大序号（不是条数！见类注释 20261009 修复说明），
     *                  用于让多实例重启后的起始序号尽量不撞车
     * @return 单号
     */
    public String next(String prefix, long seedCount) {
        LocalDate today = LocalDate.now();
        if (!today.equals(counterDate)) {
            synchronized (this) {
                if (!today.equals(counterDate)) {
                    counterDate = today;
                    // 跨天重置为 0 而不是保留旧值：单号带日期段，跨天后序号重新从 1 开始才符合人的直觉
                    lastIssued.set(0L);
                }
            }
        }
        // 20261009-audit：本进程已发出水位与外部种子取更大者再自增。
        // seedCount 每次实时查库会包含本进程刚插入的单，若与 local 简单相加会重复计数导致跳号；
        // 改为 max + 1 后：进程内单调（水位兜底）、重启后从库内最大序号续起（种子兜底）。
        long seq;
        synchronized (this) {
            seq = Math.max(seedCount, lastIssued.get()) + 1L;
            lastIssued.set(seq);
        }
        return String.format("%s%s%0" + SEQ_WIDTH + "d", prefix, today.format(DATE_PART), seq);
    }

    /**
     * 生成周期预约的父单号（在子单号前加 {@code P}）。
     * 20261007-chenweihua：父单不占库存、只作分组，用独立前缀避免运营按单号前缀统计时把它算成正式单。
     *
     * @param prefix    单号前缀
     * @param seedCount 当日已有单量
     * @return 父单号
     */
    public String nextParent(String prefix, long seedCount) {
        return "P" + next(prefix, seedCount);
    }
}
