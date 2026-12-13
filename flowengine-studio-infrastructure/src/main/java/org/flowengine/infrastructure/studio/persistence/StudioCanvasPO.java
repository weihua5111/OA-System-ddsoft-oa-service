package org.flowengine.infrastructure.studio.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;
import lombok.experimental.Accessors;

/** studio_canvas 持久化对象（M4 studio B1 批：表映射注解只允许出现在基础设施侧，字段集与纯化前实体逐字一致）。 */
@Data
@Accessors(chain = true)
@TableName("studio_canvas")
public class StudioCanvasPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long projectId;

    /** 画布名称 */
    private String canvasName;

    private Integer sortOrder;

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
