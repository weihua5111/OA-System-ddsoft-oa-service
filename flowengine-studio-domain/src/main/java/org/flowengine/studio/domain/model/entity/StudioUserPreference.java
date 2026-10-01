package org.flowengine.studio.domain.model.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * Studio 用户偏好（设备无关，跨会话同步）
 * <p>
 * 对应表 studio_user_preference。
 * key 对应用户偏好（theme/grid/showGrid/snapToGuide/左右面板宽度等），
 * value 存 JSON 文本，整块读写，不拆列。
 *
 * 开发日期：2026-09-30
 * 作者：chenweihua
 */
@Data
@Accessors(chain = true)
@TableName("studio_user_preference")
public class StudioUserPreference implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键（雪花） */
    @TableId(type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 所属用户 */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long userId;

    /** 偏好键 */
    private String preferenceKey;

    /** 偏好值 JSON 文本 */
    private String preferenceValue;

    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
    private String delFlag;
}