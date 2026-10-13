package org.flowengine.form.application.formdata;

/**
 * 20261013-chenweihua: 物理表同步状态
 *
 * <p><b>存在意义</b>：建表是异步的（设计器有 900ms 防抖自动保存，同步 DDL 会阻塞核心路径），
 * 所以「表单保存成功」到「物理表建好」之间存在一个不一致窗口。
 * 原实现 {@code ensurePhysicalTableAsync} 失败只打 {@code log.warn}，
 * 用户点了保存看到「成功」，但表可能根本没建起来（E13）。
 *
 * <p>本枚举让这个窗口<b>可观测</b>：前端轮询状态接口，据此弹出
 * 「正在新建物理表…」/「创建成功」/「失败但数据安全」三种提示。</p>
 *
 * <p><b>状态机</b>：
 * <pre>
 *   PENDING ──(异步线程开始)──▶ SYNCING ──▶ SUCCESS ──▶ (终态)
 *                    │                        │
 *                    │                        └──▶ FAILED ──(重试)──▶ SYNCING
 *                    └──(DDL 异常/无字段)──────▶ FAILED / NOT_REQUIRED
 * </pre>
 * </p>
 *
 * <p><b>设计取舍</b>：为什么不用 Spring Batch / 消息队列的状态表？
 * 建表是低频操作（每个表单保存一次），且必须在同一进程内拿到 JdbcTemplate 连接。
 * 引入 MQ 只会增加部署复杂度而不带来任何收益。</p>
 *
 * @author chenweihua
 */
public enum PhysicalTableStatus {

    /**
     * 已排队，异步任务尚未开始
     *
     * <p>保存接口刚返回时的初始态。此时前端应显示「已保存，正在准备…」而不是成功。</p>
     */
    PENDING,

    /**
     * 正在建表/同步列
     *
     * <p>前端应显示「正在新建物理表 {tableName}…」这类带动态信息的提示。</p>
     */
    SYNCING,

    /**
     * 已就绪，物理表与 schema 完全一致
     *
     * <p>前端可显示统计信息（新增几个字段、退役几个字段、共几列）。</p>
     */
    SUCCESS,

    /**
     * 失败
     *
     * <p>🔴 关键语义：<b>表单内容本身已保存成功，仅物理表未同步</b>。
     * 前端提示文案必须说清数据是否安全，不能让用户以为表单没保存。</p>
     */
    FAILED,

    /**
     * 该表单版本不需要物理表（如无字段定义的纯草稿）
     *
     * <p>不是错误状态，前端不提示任何东西。</p>
     */
    NOT_REQUIRED;

    /**
     * 从数据库字符串反解枚举
     *
     * <p>🔴 未知值一律返回 {@link #PENDING} 而非抛异常：状态表是「观测设施」，
     * 它坏了不该让建表流程本身失败。而且 {@code NOT_REQUIRED} 之外的中间态
     * 都可重试，降级为 PENDING 是安全的。</p>
     *
     * @param code 数据库中的 status 值，可为 null / 空 / 非法
     * @return 对应枚举；无法识别时返回 PENDING
     */
    public static PhysicalTableStatus fromCode(String code) {
        if (code == null || code.isBlank()) {
            return PENDING;
        }
        String trimmed = code.trim();
        for (PhysicalTableStatus v : values()) {
            if (v.name().equalsIgnoreCase(trimmed)) {
                return v;
            }
        }
        return PENDING;
    }

    /**
     * 是否为终态（不再变化）
     *
     * <p>用于前端决定「还要继续轮询吗」。SUCCESS / FAILED / NOT_REQUIRED 是终态，
     * 前端轮询到终态即停止定时器，避免空转打爆后端。</p>
     */
    public boolean isTerminal() {
        return this == SUCCESS || this == FAILED || this == NOT_REQUIRED;
    }

    /**
     * 是否处于「进行中」（需要继续轮询）
     */
    public boolean isInProgress() {
        return this == PENDING || this == SYNCING;
    }
}
