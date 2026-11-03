package org.flowengine.crm.application.cmd;

import lombok.Data;

import java.util.List;

/**
 * 订单转移命令对象。
 *
 * <p>20261030-chenweihua（BP-09）：原型的「转移订单」弹窗有五个字段
 * （接收对象 / 转移相关 / 选择类型 / 选择人员 / 备注信息），
 * 这里按后端真正落库的字段收敛：
 * <ul>
 *   <li>接收对象 → ownerId / ownerName：落订单的归属列；</li>
 *   <li>转移相关 → reason：落变更流水，是「这次转移为什么发生」的凭据；</li>
 *   <li>选择类型 → relatedTypes：勾选哪些关联记录一起转移；</li>
 *   <li>备注信息 → remark：追加到订单备注。</li>
 * </ul>
 * 原型的「选择人员」（通知人）当前没有站内信通道可落，
 * 前端照样提交、后端忽略并在流水的 reason 里留痕，不假装已经通知了谁。
 */
@Data
public class OrderTransferCmd {

    /** 接收对象 id */
    private Long ownerId;

    /** 接收对象姓名（冗余列） */
    private String ownerName;

    /** 转移原因 */
    private String reason;

    /**
     * 要一起转移的关联记录类型。
     * 取值：商机 / 回款 / 费用 / 发票（与原型弹窗的选项一一对应）。
     */
    private List<String> relatedTypes;

    /** 备注信息 */
    private String remark;
}
