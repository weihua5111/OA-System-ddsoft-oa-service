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
 * Studio 页面
 * <p>
 * 对应数据库表 studio_page。一个项目含一至多个页面，页面承载全部节点数据。
 *
 * 20260916-chenweihua: 节点数据以整页 JSON 快照存于 content 字段，不建行级节点表。
 * 原因是编辑器本身就是「整页读入内存 → 编辑 → 整页保存」的模型，
 * 快照方案与之一致，且省去服务端树结构重组逻辑。
 * 2000 节点的快照约 0.5–2MB，由业务层限制上限 8MB 防止异常数据。
 *
 * 列类型用 text 而非 jsonb：本场景是整块读写，不依赖 PG 的 JSON 查询能力，
 * text 省掉 jsonb 的解析与 key 重排开销，且能直接用 MyBatis-Plus BaseMapper 自动映射，
 * 无需为每张表注册 TypeHandler。
 *
 * @author chenweihua
 */
@Data
@Accessors(chain = true)
@TableName("studio_page")
public class StudioPage implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键ID（雪花ID，序列化为字符串避免前端精度丢失） */
    @TableId(type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 所属项目ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long projectId;

    /** 归属画布ID（文档 17；迁移后非空） */
    @JsonSerialize(using = ToStringSerializer.class)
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
     * 20260922-chenweihua
     */
    private LocalDateTime deletedAt;

    /** 逻辑删除标志（0存在 1删除；回收站彻底删除才置 1） */
    private String delFlag;
}
