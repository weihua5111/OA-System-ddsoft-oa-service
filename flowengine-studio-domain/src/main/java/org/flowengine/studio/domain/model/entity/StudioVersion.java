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
 * Studio 版本快照
 * <p>
 * 对应数据库表 studio_version。只增不改，用于「保存版本 / 恢复到版本」。
 * 独立成表而非塞进 studio_page，是为了避免主表膨胀、并支持版本单独清理。
 *
 * 20260916-chenweihua: 本实体没有 updateBy/updateTime —— 快照语义上不可修改，
 * 保留这两个字段会给人「可以改历史版本」的错误暗示。
 *
 * @author chenweihua
 */
@Data
@Accessors(chain = true)
@TableName("studio_version")
public class StudioVersion implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键ID（雪花ID） */
    @TableId(type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 所属项目ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long projectId;

    /** 来源页面ID（整文档快照时为 null） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long pageId;

    /** 版本标签（用户填写，如「改版前」） */
    private String versionLabel;

    /** 快照内容 JSON 字符串 */
    private String snapshot;

    /** 快照中的节点数量，用于列表展示 */
    private Integer nodeCount;

    /** 创建者 */
    private String createBy;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 逻辑删除标志（0存在 1删除） */
    private String delFlag;
}
