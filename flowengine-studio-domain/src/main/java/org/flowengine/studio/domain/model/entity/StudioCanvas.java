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
 * Studio 画布（文档 17 方案 B）
 * <p>
 * 对应 studio_canvas。一份项目可含多画布；页面经 canvas_id 归属画布。
 * deleted_at 非空表示进回收站（N3 完善）；列表默认过滤。
 *
 * @author chenweihua
 */
@Data
@Accessors(chain = true)
@TableName("studio_canvas")
public class StudioCanvas implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long projectId;

    /** 画布名称 */
    private String canvasName;

    private Integer sortOrder;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long folderId;

    private Integer width;

    private Integer height;

    /** 画布级背景 JSON；null 表示继承文档 */
    private String background;

    /** 非空 = 回收站 */
    private LocalDateTime deletedAt;

    private Integer revision;

    private String createBy;

    private LocalDateTime createTime;

    private String updateBy;

    private LocalDateTime updateTime;

    private String delFlag;
}
