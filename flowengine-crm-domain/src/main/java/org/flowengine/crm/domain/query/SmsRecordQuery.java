package org.flowengine.crm.domain.query;

import lombok.Data;
import lombok.experimental.Accessors;

import java.time.LocalDate;

/**
 * 短信记录查询条件。
 * 20261026-chenweihua：筛选位放在领域层，基础设施层的仓储实现与应用层都要用。
 *
 * <p><b>ownerId 保留但不参与过滤</b>：短信记录里存的是 creator_id 没有 owner_id，
 * 拿 ownerId 去筛会落到一个不存在的列上；按人筛请用 creatorId。
 *
 * <p><b>日期区间落在发送时间上</b>：这一列是短信记录的业务时刻且有索引，
 * 「某段时间发了多少条短信」是这张表最主要的用法。
 */
@Data
@Accessors(chain = true)
public class SmsRecordQuery {

    /** 关键字：匹配接收号码 / 关联业务名称 */
    private String keyword;

    /** 数据范围口径：mine 我的 / subordinate 下属 / collaborated 我协作的 / all 全部（仅超管）；不传按 mine。
     *  20261106-chenweihua：本表归属列是 creator_id（原 ownerId 是个没人读的死字段，已删），
     *  应用层把口径写进 creatorId，与下面的显式 creatorId 筛选是同一个条件。 */
    private String scope;

    /** 归属部门 */
    private Long deptId;

    /** 发送时间起（含） */
    private LocalDate dateStart;

    /** 发送时间止（含） */
    private LocalDate dateEnd;

    /** 关联业务类型：lead / customer / opportunity / order */
    private String bizType;

    /** 关联业务对象 id */
    private Long bizId;

    /** 发送状态：sent 已发送 / failed 发送失败 */
    private String status;

    /** 创建人 id（短信记录表用 creator_id 记创建人，且该列有索引） */
    private Long creatorId;
}
