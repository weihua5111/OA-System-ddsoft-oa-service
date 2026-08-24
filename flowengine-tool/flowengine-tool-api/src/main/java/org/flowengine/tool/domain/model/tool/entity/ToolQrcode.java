package org.flowengine.tool.domain.model.tool.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 20260329-陈伟华-二维码实体
 * 迁移自 jeespring-framework/qrcode/QRCodeMsg.java
 */
@Data
@TableName("fe_tool_qrcode")
public class ToolQrcode implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键ID */
    @TableId(type = IdType.ASSIGN_ID)
    private String id;

    /** 二维码名称 */
    private String name;

    /** 二维码内容 */
    private String content;

    /** 访问URL */
    private String url;

    /** 二维码宽度 */
    private Integer width;

    /** 二维码高度 */
    private Integer height;

    /** 格式（PNG/JPEG/GIF） */
    private String format;

    /** 有效期类型（0:永久 1:临时） */
    private String expireType;

    /** 过期时间 */
    private LocalDateTime expireTime;

    /** 访问次数 */
    private Integer visitCount;

    /** 二维码图片URL */
    private String imageUrl;

    /** 备注 */
    private String remark;

    /** 创建人 */
    @TableField(fill = FieldFill.INSERT)
    private String createBy;

    /** 创建时间 */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    /** 更新人 */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private String updateBy;

    /** 更新时间 */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    /** 删除标志（0:正常, 1:删除） */
    @TableLogic
    private String delFlag;

    /** 租户编码 */
    private String tenantCode;
}
