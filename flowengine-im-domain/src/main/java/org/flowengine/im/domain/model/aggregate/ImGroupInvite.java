package org.flowengine.im.domain.model.aggregate;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * IM 群邀请链接实体
 *
 * <p>一个 token 对应一个群的入群凭证：链接/二维码携带 token，
 * 群外用户凭 token 调 /fe/im/group/invite/join 自助入群。
 * 失效只有两条口径：过期时间到期，或使用次数达到上限（maxUses=0 表示不限次数）。</p>
 *
 * 20261206-chenweihua
 */
@TableName("im_group_invite")
public class ImGroupInvite implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId
    private String id;
    private String groupId;
    private String token;
    /** 生成邀请的用户 ID（bigint，与 im_group_member.user_id 同口径） */
    private Long inviterId;
    private String inviterName;
    private LocalDateTime expireTime;
    /** 最大使用次数，0 表示不限次数 */
    private Integer maxUses;
    private Integer usedCount;
    private LocalDateTime createTime;
    private String tenantId;

    public ImGroupInvite() {}

    /** 是否已过期（expireTime 为空按不过期处理，兼容历史数据） */
    public boolean isExpired() {
        return expireTime != null && LocalDateTime.now().isAfter(expireTime);
    }

    /** 是否已用尽次数（maxUses<=0 视为不限次数） */
    public boolean isExhausted() {
        return maxUses != null && maxUses > 0 && usedCount != null && usedCount >= maxUses;
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getGroupId() { return groupId; }
    public void setGroupId(String groupId) { this.groupId = groupId; }
    public String getToken() { return token; }
    public void setToken(String token) { this.token = token; }
    public Long getInviterId() { return inviterId; }
    public void setInviterId(Long inviterId) { this.inviterId = inviterId; }
    public String getInviterName() { return inviterName; }
    public void setInviterName(String inviterName) { this.inviterName = inviterName; }
    public LocalDateTime getExpireTime() { return expireTime; }
    public void setExpireTime(LocalDateTime expireTime) { this.expireTime = expireTime; }
    public Integer getMaxUses() { return maxUses; }
    public void setMaxUses(Integer maxUses) { this.maxUses = maxUses; }
    public Integer getUsedCount() { return usedCount; }
    public void setUsedCount(Integer usedCount) { this.usedCount = usedCount; }
    public LocalDateTime getCreateTime() { return createTime; }
    public void setCreateTime(LocalDateTime createTime) { this.createTime = createTime; }
    public String getTenantId() { return tenantId; }
    public void setTenantId(String tenantId) { this.tenantId = tenantId; }
}
