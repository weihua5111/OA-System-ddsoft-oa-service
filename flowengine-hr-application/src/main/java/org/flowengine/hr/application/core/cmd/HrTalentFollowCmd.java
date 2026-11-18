package org.flowengine.hr.application.core.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 人才跟进追加入参（B4-T4 Important-1 根治：专用端点 POST /hr/talent/{id}/follow）。
 * 20261117-chenweihua：前端 talent.vue addFollow 只提交 text；time/by 服务端赋值
 * （followTime=now / followBy=登录昵称，审计防伪造，照 OfferEffectServiceImpl 沉淀口径），
 * 不接受客户端携带——通用 HrTalentCmd 无 follows 字段，跟进写不走通用 update（静默丢数据根治）。
 */
@Data
public class HrTalentFollowCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 跟进内容（必填，空白拒绝；服务端 trim 后落 hr_talent_follow.content） */
    private String text;
}