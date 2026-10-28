package org.flowengine.crm.domain.query;

import lombok.Data;
import lombok.experimental.Accessors;

import java.time.LocalDate;

/**
 * 通话记录查询条件。
 * 20261026-chenweihua：筛选位放在领域层，基础设施层的仓储实现与应用层都要用。
 *
 * <p><b>ownerId 保留但不参与过滤</b>：通话记录里存的是 caller_id 没有 owner_id，
 * 拿 ownerId 去筛会落到一个不存在的列上。
 *
 * <p><b>日期区间落在通话时间上</b>：这一列是通话记录的业务时刻且有索引，
 * 「某段时间内打了多少通电话」是这张表最主要的用法。
 */
@Data
@Accessors(chain = true)
public class CallRecordQuery {

    /** 关键字：匹配通话编号 / 关联业务名称 / 主叫人姓名 / 被叫号码 */
    private String keyword;

    /** 归属人；通话记录表没有 owner_id 列，此字段保留只为与全模块 Query 形状一致，不参与过滤 */
    private Long ownerId;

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
