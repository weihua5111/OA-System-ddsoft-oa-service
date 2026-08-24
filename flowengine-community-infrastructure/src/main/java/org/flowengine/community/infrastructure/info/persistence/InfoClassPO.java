package org.flowengine.community.infrastructure.info.persistence;

import com.baomidou.mybatisplus.annotation.TableName;
import org.flowengine.community.infrastructure.community.persistence.CommunityBasePO;
import lombok.Getter;
import lombok.Setter;

/**
 * 信息分类表（对齐旧表 knowledge_class）
 * <p>
 * 分类挂在栏目下，文章可直接归属到分类。
 *
 * @author flowengine
 * @since JDK 25
 */
@Getter
@Setter
@TableName("info_class")
public class InfoClassPO extends CommunityBasePO {

    /** 所属栏目ID */
    private String columnId;

    /** 模块ID */
    private String moduleId;

    /** 分类名称 */
    private String name;

    /** 排序号（越小越靠前） */
    private Integer sort;

    /** 管理权限位(1可加精 2可置顶 3可删评论 4可置顶评论，可组合) */
    private String managerAuth;

    /** 背景类型(1背景色 2背景图) */
    private Integer backgroundType;

    /** 背景色 */
    private String backgroundColor;

    /** 背景图URL */
    private String backgroundImage;

    /** 分类简介 */
    private String description;

    /** Logo图标URL */
    private String logo;

    /** 关联应用标识(JSON) */
    private String application;

    /** 关联应用名称(JSON，与application对应) */
    private String applicationName;

    /** 展示标题 */
    private String title;

    /** 字体大小 */
    private String fontSize;

    /** 字体颜色 */
    private String fontColor;

    /** 可见权限用户ID列表(JSON，兼容旧版权限配置) */
    private String userList;
}