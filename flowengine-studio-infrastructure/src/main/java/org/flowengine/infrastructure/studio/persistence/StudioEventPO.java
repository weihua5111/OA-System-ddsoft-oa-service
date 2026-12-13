package org.flowengine.infrastructure.studio.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;
import lombok.experimental.Accessors;

/** studio_event 持久化对象（M4 studio B3 批：表映射注解只允许出现在基础设施侧，字段集与纯化前实体逐字一致）。 */
@Data
@Accessors(chain = true)
@TableName("studio_event")
public class StudioEventPO {

    /** 主键（雪花） */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 所属项目 */
    private Long projectId;

    /** 所属页面 */
    private Long pageId;

    /** 组件节点 ID；页面事件为空串 */
    private String nodeId;

    /** page / component */
    private String scope;

    /**
    * 触发器枚举。
    * PG 列名 trigger 需引用标识符，否则 SQL 会把 TRIGGER 当关键字。
    */
    @TableField("\"trigger\"")
    private String trigger;

    /** delay 毫秒 / 键码等，可空 */
    private String triggerParam;

    /** 动作链 JSON 文本 */
    private String actions;

    /** 同对象下顺序 */
    private Integer sortNo;

    /** 1 启用 / 0 禁用 */
    private String enabled;

    /** 乐观锁 */
    private Integer revision;

    private String createBy;

    private LocalDateTime createTime;

    private String updateBy;

    private LocalDateTime updateTime;

    private String delFlag;

    /**
    * 前端临时 ID（不落库）。
    * 新增时客户端带 nextId，保存后用雪花 id 回写内存模型。
    */
    @TableField(exist = false)
    private String tempId;
}
