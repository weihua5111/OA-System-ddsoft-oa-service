package org.flowengine.infrastructure.im.po;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.LocalDateTime;

/**
 * 20260328-ChenWeihua-Add, IM Attention User PO for im_attention_user table
 * @author ChenWeihua
 * @note JDK 25 + Lombok proc=full - getter/setter
 */
@TableName("im_attention_user")
public class ImAttentionUserPO {

    @TableId(value = "id", type = IdType.INPUT)
    private String id;
    private String fromId;
    private String toUserId;
    private String isAttention;
    private LocalDateTime createDate;
    private Integer isShow;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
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