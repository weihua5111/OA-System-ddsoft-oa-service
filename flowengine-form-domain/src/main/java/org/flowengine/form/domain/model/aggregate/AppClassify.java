package org.flowengine.form.domain.model.aggregate;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 应用分类聚合根
 *
 */
@Data
@EqualsAndHashCode(callSuper = false)
@TableName("fe_app_classify")
public class AppClassify implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private String id;

    /** 分类名称 */
    private String groupName;

    /** 父级ID */
    private String parentId;

    /** 图标 */
    private String icon;

    /** App图标 */
    private String appIcon;

    /** 简介图 */
    private String displayDiagram;

    /** 背景图片 */
    private String backgroundImage;

    /** 排序 */
    private Integer sort;

    /** 置顶 */
    private Integer topping;

    /** 列表样式 */
    private String listStyle;

    /** PC显示 */
    private String pcShow;

    /** App显示 */
    private String appShow;

    /** 简介 */
    private String briefIntroduction;

    /** 标题颜色 */
    private String titleColour;

    /** 简介颜色 */
    private String briefIntroductionColour;

    /** 待办工作 */
    private String agencyWork;

    /** 已办工作 */
    private String workDone;

    /** 分组参数 */
    private String groupParameter;

    /** 标题 */
    private String title;

    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;

    @TableLogic
    private Integer delFlag;

    private String remark;

    // 20261212-chenweihua 根节点判定收进实体：parentId 为 "0" 或 null 即根（空串不是根，存量口径）
    /**
     * 是否根分类：父级为 "0" 或未设置。
     */
    public boolean isRoot() {
        return "0".equals(this.parentId) || this.parentId == null;
    }
}
