package org.flowengine.im.domain;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serializable;

/**
 * IM群组实体类
 *
 * @author 陈伟华
 */
@Data
@EqualsAndHashCode(callSuper = true, exclude = "delFlagInt")
@TableName("im_group")
public class ImGroupPO extends BaseEntity implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_UUID)
    @TableField("group_id")
    private String id;

    private String groupName;

    @TableField("group_avatar")
    private String avatar;

    private String description;

    private String groupType;

    @TableField("create_user")
    private Long createUser;

    private String ownerName;

    private String status;

    private String isTop;

    private String isSaved;

    @TableField("app_list_json")
    private String extData;

    private String groupNum;

    @TableField("del_flag")
    private Integer delFlagInt;

    @Override
    public String getDelFlag() {
        return delFlagInt != null ? String.valueOf(delFlagInt) : "0";
    }

    @Override
    public void setDelFlag(String delFlag) {
        this.delFlagInt = (delFlag != null && !delFlag.isEmpty()) ? Integer.parseInt(delFlag) : 0;
    }

    public String getGroupId() {
        return this.id;
    }

    public void setGroupId(String groupId) {
        this.id = groupId;
    }
}
