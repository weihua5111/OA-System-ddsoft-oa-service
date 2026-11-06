package org.flowengine.crm.domain.query;

import lombok.Data;
import lombok.experimental.Accessors;

import java.time.LocalDate;

/**
 * 短信群发查询条件。
 * 20261026-chenweihua：筛选位放在领域层，基础设施层的仓储实现与应用层都要用；
 * 放在应用层会让基础设施层反向依赖应用层。
 *
 * <p><b>ownerId 保留但不参与过滤</b>：群发表里存的是 creator_id 没有 owner_id，
 * 拿 ownerId 去筛会落到一个不存在的列上；按人筛请用 creatorId。
 *
 * <p><b>日期区间落在创建时间上</b>：群发列表里绝大多数是还没发的任务（草稿、待审核），
 * 这些任务没有 send_time；按发送时间筛会把没发过的任务全部筛掉，用户以为任务丢了。
 */
@Data
@Accessors(chain = true)
public class SmsTaskQuery {

    /** 关键字：匹配任务编号 / 任务名称 */
    private String keyword;

    /** 数据范围口径：mine 我的 / subordinate 下属 / collaborated 我协作的 / all 全部（仅超管）；不传按 mine。
     *  20261106-chenweihua：本表归属列是 creator_id（原 ownerId 是个没人读的死字段，已删），
     *  应用层把口径写进 creatorId，与下面的显式 creatorId 筛选是同一个条件。 */
    private String scope;

    /** 归属部门 */
    private Long deptId;

    /** 创建时间起（含） */
    private LocalDate dateStart;

    /** 创建时间止（含） */
    private LocalDate dateEnd;

    /** 状态：draft / pending_audit / audit_failed / pending_send / sent */
    private String status;

    /**
     * 审核状态筛选（群发审核页用）。
     *
     * 20261027-chenweihua：审核页与记录页看的是同一张表，但口径不同 ——
     * 记录页按「群发状态」筛，审核页按「审核状态」筛（等待审核 / 审核通过 / 审核否决）。
     * 而后端群发状态把「审核结论」与「发送进度」揉在一个字段里
     * （审核通过后状态直接变成 pending_send），所以审核页要能按审核结论反查。
     *
     * <p>取值：all（全部已提交审核的任务）/ pending / approved / rejected；留空则不过滤。
     */
    private String auditStatus;

    /** 创建人 id（群发表用 creator_id 记创建人，且该列有索引） */
    private Long creatorId;
}
