package org.flowengine.infrastructure.studio.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;
import lombok.experimental.Accessors;

/** studio_page 持久化对象（M4 studio B3 批：表映射注解只允许出现在基础设施侧，字段集与纯化前实体逐字一致）。 */
@Data
@Accessors(chain = true)
@TableName("studio_page")
public class StudioPagePO {

    /** 主键ID（雪花ID，序列化为字符串避免前端精度丢失） */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 所属项目ID */
    private Long projectId;

    /** 归属画布ID（文档 17；迁移后非空） */
    private Long canvasId;

    /** 页面名称 */
    private String pageName;

    /** 排序序号（同一项目内自增） */
    private Integer sortOrder;

    /** 页面宽度（px） */
    private Integer width;

    /** 页面高度（px） */
    private Integer height;

    /** 画布背景配置 JSON 字符串：{type,stops,angle,imageUrl} */
    private String background;

    /** 页面内容快照 JSON 字符串：{nodes:[],components:[],tokenCollections:[]} */
    private String content;

    /** 乐观锁版本号 */
    private Integer revision;

    /** 创建者 */
    private String createBy;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新者 */
    private String updateBy;

    /** 更新时间 */
    private LocalDateTime updateTime;

    /**
    * 非空 = 回收站（与画布 deleted_at 同口径）。
    */
    private LocalDateTime deletedAt;

    /** 逻辑删除标志（0存在 1删除；回收站彻底删除才置 1） */
    private String delFlag;
}
