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
 * Studio 项目级偏好（协作者共享）
 * <p>
 * 对应表 studio_project_preference。
 * key/value 语义同用户偏好，区别在按项目维度归集，
 * 项目内所有协作者读到同一份配置。
 *
 * 开发日期：2026-09-30
 * 作者：chenweihua
 */
@Data
@Accessors(chain = true)
@TableName("studio_project_preference")
public class StudioProjectPreference implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键（雪花） */
    @TableId(type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 所属项目 */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long projectId;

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