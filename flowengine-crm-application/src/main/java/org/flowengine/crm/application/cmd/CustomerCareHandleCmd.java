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

    /**
     * 接收号码或邮件地址（BP-07）。
     *
     * <p>20261102-chenweihua：留空时由服务端按发送渠道从联系人资料里取
     * （短信取手机号 / 邮件取邮箱）—— 让前端回传的话，
     * 这一列就只是「页面上抄了一遍联系人手机号」，没有信息量。
     */
    private String receiver;

    /**
     * 发送结果（BP-07）：sent 发送成功 / failed 发送失败。
     *
     * <p>20261102-chenweihua：留空表示「没有发送结果」——
     * 比如走电话渠道处理的关怀，送没送成系统无从得知，
     * 按项目口径缺数是 null，页面显示「—」，不能拿「成功」凑数。
     */
    private String sendStatus;
}
