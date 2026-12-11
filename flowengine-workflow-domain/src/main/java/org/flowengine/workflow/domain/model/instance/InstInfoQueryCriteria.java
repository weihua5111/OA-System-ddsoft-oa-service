package org.flowengine.workflow.domain.model.instance;

import lombok.Data;

import java.util.List;

/**
 * 流程实例查询条件（DDD 端口入参）。
 *
 * <p><b>为什么存在</b>：架构红线 R4 规定「application 层不得依赖 infrastructure 层」。
 * 原 {@code ProcessInstanceQueryService} 在 application 层直接拼装 MyBatis-Plus 的
 * {@code LambdaQueryWrapper<InstInfoPO>}，既泄漏 Wrapper 类型又泄漏 PO。
 * 本类把「要查什么」收敛为纯数据条件（全部为 JDK 类型），由 infrastructure 适配器
 * 负责翻译成 Wrapper/SQL，端口只描述意图。
 *
 * <p><b>语义约定</b>（与迁移前各调用点的 Wrapper 逐字对应）：
 * <ul>
 *   <li>字符串条件字段为 null 或空白时<b>不追加</b>对应 WHERE 条件；</li>
 *   <li>{@code name}/{@code sn} 为 LIKE 模糊匹配（迁移前 service 层已判非空后 like）；</li>
 *   <li>{@code keyword} 为 name/sn 的 OR 模糊匹配（迁移前 selector/我的相关场景）；</li>
 *   <li>{@code status}/{@code deleteStatus}/{@code delFlag} 为等值匹配；</li>
 *   <li>{@code startimeFrom}/{@code startimeTo} 为起止时间（字符串，迁移前原样下发给
 *       {@code ge/le}，含 "yyyy-MM-dd 00:00:00" / "23:59:59" 后缀，端口不做解析加工）；</li>
 *   <li>{@code orderByStartimeDesc} 为 true 时按 startime 倒序（迁移前各列表场景的口径）；</li>
 *   <li>{@code limit} 大于 0 时按 offset/limit 分页，否则不分页（selectList 语义）。</li>
 * </ul>
 *
 */
@Data
public class InstInfoQueryCriteria {

    /** 实例ID（等值） */
    private String instId;

    /** 流程键（等值） */
    private String procKey;

    /** 流程定义ID（等值，对应 proc_id 列；迁移前 queryPage 的 categoryId 也落此列） */
    private String procId;

    /**
     * 流程定义 key 前缀集合（前缀匹配，对应 proc_id 列）。
     * <p>20261204-chenweihua：监控列表按分类过滤时，分类 ID 不能直接当 proc_id 用
     * （原实现 criteria.setProcId(cateId) 永远匹配不到实例），需先把分类子树翻译成
     * 分类下全部流程定义 key 再过滤。实例表的 proc_id 是「key:版本:部署ID」形态，
     * 所以只能按「key:」前缀匹配，不能等值 IN。</p>
     */
    private List<String> procIdPrefixes;

    /** 流程名称（LIKE） */
    private String name;

    /** 流水号（LIKE） */
    private String sn;

    /** 关键字：name LIKE OR sn LIKE */
    private String keyword;

    /** 发起人（等值） */
    private String starter;

    /** 实例状态（等值） */
    private Integer status;

    /**
     * 实例状态列表（IN）。
     * <p>
     * 2 第 6 批新增：ProcessMonitorDataService.getInstListCounts 的「待处理数量」
     * 原为 {@code wrapper.in(status, 1, 2)}，与 {@link #status}（等值）无法用同一个字段表达，
     * 故新增本字段。语义约定：非空时按 {@code status IN (...)} 下发，
     * 与 {@link #status} 同时存在时以本字段为准（迁移前不存在二者并存的历史调用点）。
     */
    private List<Integer> statuses;

    /** 紧急程度（等值） */
    private String urgency;

    /** 业务键（等值） */
    private String businessKey;

    /** 业务类型（等值） */
    private String businessType;

    /** 删除状态（等值） */
    private Integer deleteStatus;

    /** 删除标志（等值） */
    private Integer delFlag;

    /** 实例ID列表（IN） */
    private List<String> instIds;

    /** 发起时间起（ge，字符串原样下发） */
    private String startimeFrom;

    /** 发起时间止（le，字符串原样下发） */
    private String startimeTo;

    // ==================== AD-002 第六批新增（ProcessInfoApplicationService 注入端口化） ====================
    // 与上方字符串版 startimeFrom/To 刻意分立：字符串版原样下发 ge/le（含边界），
    // 本组为 LocalDateTime 版 ge/lt（左闭右开，月度统计口径），参数类型与边界都不同，不可互换。

    /** 实例状态（不等，ne；null 不追加条件。统计「已办结=status≠1」用） */
    private Integer statusNe;

    /** 流程定义ID列表（IN，对应 proc_id 列；null/空不追加条件。listTo 多 key 过滤用） */
    private List<String> procIds;

    /** 发起时间下界（ge，LocalDateTime 原样下发；null 不追加条件） */
    private java.time.LocalDateTime startimeGe;

    /** 发起时间上界（lt，左开；LocalDateTime 原样下发；null 不追加条件） */
    private java.time.LocalDateTime startimeLt;

    /** 是否按 startime 倒序 */
    private boolean orderByStartimeDesc;

    /** 偏移量（limit 大于 0 时生效） */
    private int offset;

    /** 分页大小；小于等于 0 表示不分页 */
    private int limit;
}
