package org.flowengine.crm.application.cmd;

import lombok.Data;

/**
 * 客户关怀处理命令。
 * 20261026-chenweihua：独立成命令对象而不是复用关怀命令 ——
 * 这个动作只改处理状态、祝福语与发送渠道，不碰客户、联系人这些主数据。
 */
@Data
public class CustomerCareHandleCmd {

    /** 处理后状态：handled 已处理 / ignored 已忽略；传 unhandled 表示撤销已处理 */
    private String status;

    /** 祝福语内容 */
    private String wishContent;

    /** 发送渠道 */
    private String sendChannel;
}
