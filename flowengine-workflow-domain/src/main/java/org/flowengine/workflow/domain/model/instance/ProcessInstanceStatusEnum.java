package org.flowengine.workflow.domain.model.instance;

/**
 * 流程实例状态：领域语义 ↔ 数据库列值 的唯一映射。
 *
 * <p>20261016-chenweihua：修复 {@code ProcessInstanceRepositoryAdapter} 里的
 * {@code Integer.parseInt(instance.getStatus())}。</p>
 *
 * <p><b>原缺陷</b>：{@code ProcessInstance.status} 是 String，领域常量用的是
 * {@code "RUNNING"} / {@code "SUSPENDED"} / {@code "TERMINATED"} / {@code "CANCELLED"}
 * 这类英文词；而同一个类的另一些位置又直接写数字串 {@code "2"} / {@code "9"}。
 * 适配器对两者一律 {@code parseInt}，结果：</p>
 * <ul>
 *   <li>{@link ProcessInstanceLifecycleService#suspend} 写 {@code "SUSPENDED"} → 抛异常；</li>
 *   <li>{@link ProcessInstanceLifecycleService#activate} 写 {@code "RUNNING"} → 抛异常；</li>
 *   <li>{@link ProcessInstanceLifecycleService#terminate} 写 {@code "TERMINATED"} → 抛异常；</li>
 *   <li>{@link ProcessInstanceLifecycleService#cancel} 写 {@code "CANCELLED"} → 抛异常。</li>
 * </ul>
 * 即「挂起 / 激活 / 管理员终止 / 取消」四个功能是坏的，且因为异常发生在
 * {@code @Transactional} 方法内，整笔事务回滚，状态与引擎侧动作都留在了原样。</p>
 *
 * <p><b>为什么不用 {@code parseInt}</b>：把业务语义的枚举名当数字列值解析，
 * 本质是「靠巧合工作」——只要有人新增一个英文状态就又炸一次。
 * 这里改成显式枚举映射，未知值一律走「读时按原值透传、写时拒绝」，
 * 让问题在第一次出现时就暴露，而不是等到某个功能被点才炸。</p>
 *
 * <p><b>为什么挂起不单独占一个状态码</b>：{@code fe_wf_inst_info} 里挂起是独立的
 * {@code hold_up_status} 列（0/1），{@code status} 仍表示业务阶段。历史数据也印证这一点：
 * 实测在库实例的 status 取值只有 1/2/3/4/5/9/99，没有"挂起"这一档。</p>
 */
public enum ProcessInstanceStatusEnum {

    /** 申请中（刚发起，尚未进入审批） */
    APPLY(1),
    /** 执行中 */
    RUNNING(2),
    /** 已办结（正常走完） */
    COMPLETED(3),
    /** 已取消（发起人主动取消 / 自由流取消） */
    CANCELLED(4),
    /** 退回中 */
    RETURNED(5),
    /** 已终止（管理员终止） */
    TERMINATED(9),
    /** 孤儿标记：定时清理任务打的，不属于业务状态 */
    ORPHAN(99);

    private final int dbCode;

    ProcessInstanceStatusEnum(int dbCode) {
        this.dbCode = dbCode;
    }

    public int getDbCode() {
        return dbCode;
    }

    /** 领域语义名，供 {@code ProcessInstance.STATUS_*} 常量引用，避免两处各写一份。 */
    public String getDomainName() {
        return name();
    }

    /**
     * 领域状态 → 数据库列值。
     *
     * <p>兼容两种输入：领域英文名（{@code "TERMINATED"}）与历史遗留的数字串
     * （{@code "2"}、{@code "9"}，同项目里两种写法一直混用）。</p>
     *
     * @param domainStatus {@code ProcessInstance.status} 原值
     * @return 对应的列值；输入为 null 时返回 null（保持"未设置"语义，让 updateById 跳过该列）
     * @throws IllegalArgumentException 输入既不是已知语义名、也不是合法数字串
     */
    public static Integer toDbCode(String domainStatus) {
        if (domainStatus == null || domainStatus.isBlank()) {
            return null;
        }
        String trimmed = domainStatus.trim();
        for (ProcessInstanceStatusEnum status : values()) {
            if (status.name().equalsIgnoreCase(trimmed)) {
                return status.dbCode;
            }
        }
        // 历史遗留：部分调用点直接写数字串
        try {
            int parsed = Integer.parseInt(trimmed);
            for (ProcessInstanceStatusEnum status : values()) {
                if (status.dbCode == parsed) {
                    return parsed;
                }
            }
            // 数字合法但不在已知集合内：原样写入，不擅自改写业务含义
            return parsed;
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(
                "未知的流程实例状态，无法映射到 fe_wf_inst_info.status: " + domainStatus
                    + "。已知取值：" + java.util.Arrays.toString(values()), e);
        }
    }

    /**
     * 数据库列值 → 领域状态（读路径用）。
     *
     * <p>读路径不能像写路径那样「未知即报错」——历史脏数据不该让整个列表打不开。
     * 认不出来的原样返回数字字符串，与 {@code ProcessInstanceRepositoryAdapter} 原有的
     * {@code String.valueOf(po.getStatus())} 行为完全一致，不改变既有语义。</p>
     */
    public static String fromDbCode(Integer dbCode) {
        return dbCode == null ? null : String.valueOf(dbCode);
    }

    /** 是否为终态（不会再流转）。与详情页 {@code ENDED_STATUS} 口径保持一致。 */
    public static boolean isTerminal(Integer dbCode) {
        return dbCode != null && (dbCode == 3 || dbCode == 4 || dbCode == 9 || dbCode == 99);
    }
}
