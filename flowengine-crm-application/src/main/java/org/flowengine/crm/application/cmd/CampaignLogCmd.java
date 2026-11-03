package org.flowengine.crm.application.cmd;

import lombok.Data;

/**
 * 营销活动日志命令对象。
 * 20261030-chenweihua：只承载业务列，发布人与发布时间由服务端按登录态填，前端传值一律忽略。
 */
@Data
public class CampaignLogCmd {

    /** 所属活动 id（必填） */
    private Long campaignId;

    /** 日志内容 */
    private String content;
}
