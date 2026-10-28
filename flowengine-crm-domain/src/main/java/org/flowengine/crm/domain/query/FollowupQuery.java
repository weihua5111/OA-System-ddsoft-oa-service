package org.flowengine.crm.domain.query;

import lombok.Data;
import lombok.experimental.Accessors;

import java.time.LocalDate;

/**
 * 跟进记录列表查询条件。
 * 20261026-chenweihua：筛选项取自契约 §4.2（bizType/bizId/followType/creatorId/dateStart/dateEnd）。
 *
 * <p><b>没有 ownerId</b>：跟进记录是「谁做的跟进」，归属字段是 creator_id 而非 owner_id，
 * 套用其他实体的固定 ownerId 会让人以为可以按负责人筛跟进，实际库里没有这一列。
 *
 * <p>dateStart/dateEnd 落在 follow_time 上：跟进的业务时间就是跟进发生的时间，
 * 用 create_time 会让补录的历史跟进落到错误的时间段。
 */
@Data
@Accessors(chain = true)
public class FollowupQuery {

    /** 关键字：命中跟进内容 */
    private String keyword;

    /** lead / customer / opportunity / order */
    private String bizType;

    /** 业务对象主键 */
    private Long bizId;

    /** visit / phone / wechat / sms / email / qq / other */
    private String followType;

    /** 跟进创建人 */
    private Long creatorId;

    /** 数据范围预设视图：mine 我的 / subordinate 下属 / collaborated 我协作的 / public 公海；
     * 不传时由应用层按默认口径（收敛到当前登录人）处理 */
    private String scope;

    /** 归属部门 */
    private Long deptId;

    /** follow_time 下界（含） */
    private LocalDate dateStart;

    /** follow_time 上界（含） */
    private LocalDate dateEnd;
}
