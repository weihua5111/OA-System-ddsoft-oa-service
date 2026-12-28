package org.flowengine.infrastructure.im.po;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.LocalDateTime;

/**
 * Add, IM Attention User PO for im_attention_user table
 * JDK 25 + Lombok proc=full - getter/setter
 */
@TableName("im_attention_user")
public class ImAttentionUserPO {

    /**
     * 20261227-chenweihua：im_attention_user.id 是 bigint，PO 必须与列同类型。
     * 原 String 主键按字符串绑定导致 selectById 报 bigint = character varying；
     * ASSIGN_ID 由 MP 生成雪花 Long，不再用毫秒时间戳冒充主键。
     */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;
    private String fromId;
    private String toUserId;
    private String isAttention;
    private LocalDateTime createDate;
    private Integer isShow;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getFromId() { return fromId; }
    public void setFromId(String fromId) { this.fromId = fromId; }
    public String getToUserId() { return toUserId; }
    public void setToUserId(String toUserId) { this.toUserId = toUserId; }
    public String getIsAttention() { return isAttention; }
    public void setIsAttention(String isAttention) { this.isAttention = isAttention; }
    public LocalDateTime getCreateDate() { return createDate; }
    public void setCreateDate(LocalDateTime createDate) { this.createDate = createDate; }
    public Integer getIsShow() { return isShow; }
    public void setIsShow(Integer isShow) { this.isShow = isShow; }
}