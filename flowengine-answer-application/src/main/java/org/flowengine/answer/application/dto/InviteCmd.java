package org.flowengine.answer.application.dto;

import lombok.Data;

import java.util.List;

/**
 * 邀请回答入参命令（Task 10）。
 * 20261126-chenweihua：userIds 以 String 列表承载（前端雪花 id 防精度丢失），
 * Controller 经 AnswerIds.parseList 解析为 Long 后转发 InviteApplicationService；
 * ≤20/去重/剔除作者本人与邀请人本人等业务校验在应用服务，不在本 DTO。
 */
@Data
public class InviteCmd {

    /** 被邀请人 ID 列表（String 承载，≤20 个，服务内去重） */
    private List<String> userIds;
}
