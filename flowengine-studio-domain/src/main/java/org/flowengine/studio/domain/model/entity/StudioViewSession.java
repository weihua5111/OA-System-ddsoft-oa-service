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
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Studio 视口会话缓存（刷新后还原）
 * <p>
 * 对应表 studio_view_session。
 * 以 用户×项目×页面 为唯一维度记录视口平移与缩放，
 * 配合 localStorage 实现「刷新还原 + 跨设备同步」双路径。
 *
 * 开发日期：2026-09-30
 * 作者：chenweihua
 */
@Data
@Accessors(chain = true)
@TableName("studio_view_session")
public class StudioViewSession implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键（雪花） */
    @TableId(type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 所属用户 */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long userId;

    /** 所属项目 */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long projectId;

    /** 所属页面 */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long pageId;

    /** 视口平移 X（世界坐标） */
    private BigDecimal viewX;

    /** 视口平移 Y（世界坐标） */
    private BigDecimal viewY;

    /** 视口缩放比，1 为 100% */
    private BigDecimal viewZoom;

    private LocalDateTime updateTime;
    private String delFlag;
}