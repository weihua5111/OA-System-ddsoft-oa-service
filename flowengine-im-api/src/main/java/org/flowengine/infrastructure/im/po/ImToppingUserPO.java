package org.flowengine.infrastructure.im.po;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.LocalDateTime;

/**
 * 20260328-ChenWeihua-Add, IM Topping User PO for im_topping_user table
 * @author ChenWeihua
 * @note JDK 25 + Lombok proc=full - getter/setter
 */
@TableName("im_topping_user")
public class ImToppingUserPO {

    @TableId(value = "id", type = IdType.INPUT)
    private String id;
    private String toUserId;
    private String userId;
    private LocalDateTime createDate;
    private Integer isShow;
    private String type;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getToUserId() { return toUserId; }
    public void setToUserId(String toUserId) { this.toUserId = toUserId; }
    public String getUserId() { return userId; }
    public void setUserId(String userId) { this.userId = userId; }
    public LocalDateTime getCreateDate() { return createDate; }
    public void setCreateDate(LocalDateTime createDate) { this.createDate = createDate; }
    public Integer getIsShow() { return isShow; }
    public void setIsShow(Integer isShow) { this.isShow = isShow; }
    public String getType() { return type; }
    public void setType(String type) { this.type = type; }
}