package org.flowengine.panel.domain.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 面板模板视图对象
 *
 * @author 陈伟华
 */
@Data
public class PanelTemplateVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键ID */
    private String id;

    /** 模板名称 */
    private String templateName;

    /** 模板编码 */
    private String templateCode;

    /** 模板类型: 1-官方模板 2-自定义模板 */
    private Integer templateType;

    /** 模板类型名称 */
    private String templateTypeName;

    /** 预览图 */
    private String previewImage;

    /** 模板配置JSON */
    private String configJson;

    /** 面板项配置JSON */
    private String itemsJson;

    /** 分类: general/project/task/workflow */
    private String category;

    /** 分类名称 */
    private String categoryName;

    /** 标签(JSON数组) */
    private String tags;

    /** 使用次数 */
    private Integer useCount;

    /** 是否推荐: 0-否 1-是 */
    private Integer isRecommend;

    /** 状态: 1-草稿 2-已发布 */
    private Integer status;

    /** 状态名称 */
    private String statusName;

    /** 排序 */
    private Integer sort;

    /** 创建者 */
    private String createBy;

    /** 创建时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    /** 更新者 */
    private String updateBy;

    /** 更新时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;
}
