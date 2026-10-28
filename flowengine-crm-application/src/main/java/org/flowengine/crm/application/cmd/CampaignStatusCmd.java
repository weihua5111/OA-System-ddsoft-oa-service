package org.flowengine.crm.application.cmd;

import lombok.Data;

/**
 * 营销活动状态流转命令。
 * 20261026-chenweihua：独立成命令对象而不是复用活动命令 ——
 * 这个动作只改状态，不碰活动的其它字段；
 * 复用活动命令的话，前端一个状态按钮就得把整条活动重新提交一遍，
 * 期间活动其它字段被别人改过就会把人家的修改覆盖掉。
 */
@Data
public class CampaignStatusCmd {

    /** 目标状态：not_started / doing / finished / locked / void */
    private String status;
}
