package org.flowengine.crm.domain.query;

import lombok.Data;
import lombok.experimental.Accessors;

import java.time.LocalDate;

/**
 * 客户关怀查询条件。
 * 20261026-chenweihua：筛选位放在领域层，基础设施层的仓储实现与应用层都要用。
 *
 * <p>dateStart / dateEnd 落在生日上：关怀提醒本来就是按生日时间轴排的，
 * 筛在别的列上会出现「按生日筛不出那条记录」的现象。
 *
 * <p><b>ownerId / deptId 是本表自己的列</b>（20261106-chenweihua 补）：关怀提醒的归属
 * 就是「这条提醒对应的客户归谁」，所以在生成提醒时从关联客户冗余一份 owner_id / dept_id，
 * 查询期直接命中本表列，不用为了拿归属去 join 客户表 —— CRM 域有「零裸 SQL / 零 XML」红线，
 * 而跨表 EXISTS 子查询在 LambdaQueryWrapper 里表达不出来。
 * 公海客户（owner_id 为空）的提醒不属于任何人的待办，这是预期行为。
 */
@Data
@Accessors(chain = true)
public class CustomerCareQuery {

    /** 关键字：匹配客户名称 / 联系人姓名 */
    private String keyword;

    /** 归属人 id（本表无此列，不参与过滤） */
    private Long ownerId;
    /** 数据范围预设视图：mine 我的 / subordinate 下属 / collaborated 我协作的 / public 公海；
     * 不传时由应用层按默认口径（收敛到当前登录人）处理 */
    private String scope;
    /** 归属部门 id（本表无此列，不参与过滤） */
    private Long deptId;

    /** 生日起（含） */
    private LocalDate dateStart;

    /** 生日止（含） */
    private LocalDate dateEnd;

    /** 处理状态：unhandled / handled / ignored / expired（expired 为查询期算出） */
    private String status;

    /** 关怀类型：birthday / holiday */
    private String careType;

    /**
     * 发送方式。
     *
     * 20261028-chenweihua：原型《祝福记录》有一档「发送方式」筛选（短信 / 邮件），
     * 关怀表上有 send_channel 列，这里把它开放成查询入参，让筛选能真正下发到后端，
     * 而不是在前端对当前页做假过滤。
     */
    private String sendChannel;

    /**
     * 发送状态（BP-07）。
     *
     * <p>20261102-chenweihua：原型《祝福记录》有一档「发送状态」筛选，
     * 此前 CustomerCareQuery 没有这个入参，筛选位只能禁用；
     * 表上补了 send_status 列之后，这里把它开放成查询入参，
     * 让筛选能真正下发到后端，而不是在前端对当前页做假过滤。
     *
     * <p>取值：sent 发送成功 / failed 发送失败。
     */
    private String sendStatus;

    /** 客户 id */
    private Long customerId;

    /** 联系人 id */
    private Long contactId;
}
