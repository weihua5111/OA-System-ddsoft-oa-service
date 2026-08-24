package org.flowengine.panel.domain.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 面板模板实体
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@TableName("panel_template")
public class PanelTemplate implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键ID */
    @TableId(type = IdType.ASSIGN_ID)
    private String id;

    /** 模板名称 */
    private String templateName;

    /** 模板编码 */
    private String templateCode;

    /** 模板类型: 1-官方模板 2-自定义模板 */
    private Integer templateType;

    /** 预览图 */
    private String previewImage;

    /** 模板配置JSON */
    private String configJson;

    /** 面板项配置JSON */
    private String itemsJson;

    /** 分类: general/project/task/workflow */
    private String category;

    /** 标签(JSON数组) */
    private String tags;

    /** 使用次数 */
    private Integer useCount;

    /** 是否推荐: 0-否 1-是 */
    private Integer isRecommend;

    /** 状态: 1-草稿 2-已发布 */
    private Integer status;

    /** 排序 */
    private Integer sort;

    /** 创建者 */
    @TableField(fill = FieldFill.INSERT)
    private String createBy;

    /** 创建时间 */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    /** 更新者 */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private String updateBy;

    /** 更新时间 */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    /** 删除标志: 0-正常 1-删除 */
    @TableLogic
    private Integer delFlag;
}
