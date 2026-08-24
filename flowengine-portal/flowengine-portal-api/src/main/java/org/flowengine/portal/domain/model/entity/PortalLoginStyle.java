package org.flowengine.portal.domain.model.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

@Data
@Accessors(chain = true)
@TableName("sys_portal_login_style")
public class PortalLoginStyle implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.INPUT)
    private String id;

    @TableField("back_ground_picture")
    private String backGroundPicture;

    private String logo;
    private String smallPicture;
    private String title1;
    private String title2;
    private String title3;
    private String color1;
    private String color2;
    private String color3;

    @TableField("bg_color")
    private String bgColor;

    @TableField("bg_color_right")
    private String bgColorRight;

    private String status;

    @TableField("sort_no")
    private Integer sortNo;

    private String position;

    @TableField("position_two")
    private String positionTwo;

    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;

    @TableLogic(value = "0", delval = "1")
    private String delFlag;

    private String tenantCode;
}
