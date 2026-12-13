package org.flowengine.infrastructure.studio.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import lombok.Data;
import lombok.experimental.Accessors;

/** studio_view_session 持久化对象（M4 studio B1 批：表映射注解只允许出现在基础设施侧，字段集与纯化前实体逐字一致）。 */
@Data
@Accessors(chain = true)
@TableName("studio_view_session")
public class StudioViewSessionPO {

    /** 主键（雪花） */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 所属用户 */
    private Long userId;

    /** 所属项目 */
    private Long projectId;

    /** 所属页面 */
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
