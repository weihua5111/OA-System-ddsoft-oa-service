package org.flowengine.crm.domain.query;

import lombok.Data;
import lombok.experimental.Accessors;

import java.time.LocalDate;

/**
 * 通话记录查询条件。
 * 20261026-chenweihua：筛选位放在领域层，基础设施层的仓储实现与应用层都要用。
 *
 * <p><b>ownerId 落在 caller_id 上</b>：通话记录表没有 owner_id 列，主叫人就是这条记录的归属人。
 * 20261106-chenweihua：此前把它当「形状对齐用的保留字段」不参与过滤，
 * 于是通话记录列表谁都收敛不到自己头上，与契约 §2.2「scope 贯穿所有列表页」冲突。
 *
 * <p><b>日期区间落在通话时间上</b>：这一列是通话记录的业务时刻且有索引，
 * 「某段时间内打了多少通电话」是这张表最主要的用法。
 */
@Data
@Accessors(chain = true)
public class CallRecordQuery {

    /** 关键字：匹配通话编号 / 关联业务名称 / 主叫人姓名 / 被叫号码 */
    private String keyword;

    /** 归属人（映射 caller_id 主叫人） */
    private Long ownerId;

    /** 数据范围口径：mine 我的 / subordinate 下属 / collaborated 我协作的 / all 全部（仅超管）；不传按 mine */
    private String scope;

    /** 归属部门 */
    private Long deptId;

    /** 通话时间起（含） */
    private LocalDate dateStart;

    /** 通话时间止（含） */
    private LocalDate dateEnd;

    /** 关联业务类型：lead / customer / opportunity / order */
    private String bizType;

    /** 关联业务对象 id */
    private Long bizId;

    /** 呼叫方向：in 呼入 / out 呼出 */
    private String direction;

    /** 接通状态：connected 已接通 / no_answer 未接通 */
    private String status;
}
