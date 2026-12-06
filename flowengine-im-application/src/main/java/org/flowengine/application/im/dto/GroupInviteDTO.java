package org.flowengine.application.im.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 群邀请链接 / 二维码响应 DTO
 *
 * <p>20261206-chenweihua：前端据此渲染「群二维码」弹窗（链接 + 二维码 + 有效期），
 * 以及扫码后的入群确认页（群名 / 头像 / 人数 / 邀请人）。</p>
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class GroupInviteDTO {
    /** 邀请令牌，前端拼成 /wecom?inviteToken=xxx 落地链接 */
    private String token;
    private String groupId;
    private String groupName;
    private String groupAvatar;
    /** 群当前成员数 */
    private Integer memberCount;
    /** 生成邀请的人（展示用） */
    private String inviterName;
    /** 过期时间（此后链接不可再用） */
    private LocalDateTime expireTime;
    /** 最大使用次数，0 表示不限 */
    private Integer maxUses;
    /** 已使用次数 */
    private Integer usedCount;
}
