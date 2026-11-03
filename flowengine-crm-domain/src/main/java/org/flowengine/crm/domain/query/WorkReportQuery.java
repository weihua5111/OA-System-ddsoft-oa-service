package org.flowengine.crm.domain.query;

import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDate;

/**
 * CRM 工作报告列表查询条件。
 * 20261026-chenweihua：ownerId 映射到 submitter_id（报告的提交人即它的归属人），
 * 因为报告表没有 owner_id 列，但通用查询外壳固定带 ownerId。
 * dateStart / dateEnd 落在 submit_time 上，与「这段时间提交的报告」这一使用场景一致。
 */
@Data
@Accessors(chain = true)
public class WorkReportQuery implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 关键字：匹配报告标题 / 编号 */
    private String keyword;

    /** 提交人（映射 submitter_id） */
    private Long ownerId;
    /** 数据范围预设视图：mine 我的 / subordinate 下属 / collaborated 我协作的 / public 公海；
     * 不传时由应用层按默认口径（收敛到当前登录人）处理 */
    private String scope;
    private Long deptId;

    /** 提交时间区间 */
    private LocalDate dateStart;

    private LocalDate dateEnd;

    /** daily / weekly / monthly */
    private String reportType;

    /** submitted / read */
    private String status;

    /** 提交人显式过滤 */
    private Long submitterId;

    /**
     * 提交关系（原型《报告统计》的三个页签）。
     *
     * <p>20261031-chenweihua（BP-13）：submitted 我提交的 / received 提交给我的 /
     * subordinate 我下属的。三个页签此前都跳同一个列表页，
     * 页签能切但筛不出东西 —— 这一档就是那三个页签各自的过滤条件。
     */
    private String relation;

    /** 接收人过滤（relation = received 时由应用层填当前登录人） */
    private Long recipientId;

    /** 排除的提交人（relation = subordinate 时排除自己 —— 自己不算自己的下属） */
    private Long excludeOwnerId;
}
