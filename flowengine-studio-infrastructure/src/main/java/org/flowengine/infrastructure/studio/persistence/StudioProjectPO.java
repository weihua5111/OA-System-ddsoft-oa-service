package org.flowengine.infrastructure.studio.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;
import lombok.experimental.Accessors;

/** studio_project 持久化对象（M4 studio B3 批：表映射注解只允许出现在基础设施侧，字段集与纯化前实体逐字一致）。 */
@Data
@Accessors(chain = true)
@TableName("studio_project")
public class StudioProjectPO {

    /**
    * 融合口径下的唯一项目类型。设计 / 原型 / 白板已合并为一个工具，
    * 不再区分三种形态，建项统一落该值。
    */
    /** 主键ID（雪花ID，序列化为字符串避免前端精度丢失） */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 项目名称 */
    private String projectName;

    /**
    * 项目类型。设计 / 原型 / 白板已融合为一个工具，三种形态不再分开，
    * 统一以 design 落库；本列仅作展示口径，不做能力限制。
    */
    private String projectType;

    /** 项目描述 */
    private String description;

    /** 画布宽度（px） */
    private Integer canvasWidth;

    /** 画布高度（px） */
    private Integer canvasHeight;

    /** 封面图地址（列表缩略图） */
    private String coverUrl;

    /** 是否收藏：0否 1是 */
    private String starred;

    /** 状态：0正常 1停用 */
    private String status;

    /** 乐观锁版本号，每次保存自增，防止多标签页并发覆盖 */
    private Integer revision;

    /**
    * 项目级组件库 JSON：{ defs, sets, tokens }。
    * 与画布实例 ID 共用同一套前端字符串 id，避免雪花表与节点引用脱节。
    * 关系表 studio_component / token 仍供独立库面板与日后团队库使用。
    */
    private String libraryJson;

    /** 创建者 */
    private String createBy;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新者 */
    private String updateBy;

    /** 更新时间 */
    private LocalDateTime updateTime;

    /** 逻辑删除标志（0存在 1删除） */
    private String delFlag;

    /**
    * 该项目的页面数，不落库，只在列表查询时回填。
    * <p>
    * 列表页卡片要显示「N 页」。原先前端对每一行再发一次
    * /project/{id}/pageCount，一页 24 张卡就是 25 个请求（实测单条 3～44ms，
    * 整批累计约 300ms 的 DB 往返）。改成列表查完一次 GROUP BY 把页数批量带回来，
    * 请求数降到 1。{@code exist = false} 保证它不参与 insert / update。
    */
    @TableField(exist = false)
    private Long pageCount;
}
