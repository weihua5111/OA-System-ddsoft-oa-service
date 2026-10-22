package org.flowengine.app.web.domain.vo;

import lombok.Data;

import java.io.Serializable;

/**
 * 我的应用VO
 * 20260515-陈伟华-我的应用返回对象
 *
 * @author 陈伟华
 * @date 2026-05-15
 */
@Data
public class NewtabMyAppVo implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 主键ID
     */
    private Long id;

    /**
     * 应用ID
     */
    private Long appId;

    /**
     * 应用名称
     */
    private String appName;

    /**
     * 应用URL
     */
    private String appUrl;

    /**
     * 应用图标
     */
    private String appIcon;

    /**
     * 排序号
     */
    private Integer sortNo;

    /**
     * 是否置顶:0-否 1-是
     *
     * 20261020-chenweihua-补该字段。
     * 原 VO 只有 sortNo 没有 isTop，而列表排序是 is_top DESC, sort_no ASC，
     * 客户端拿到列表后无法判断「哪个应用被置顶了」——只能靠数组顺序猜，
     * 一旦别处再插一条就全乱。表里本来就有这一列（newtab_my_app.is_top），
     * 只是转换时漏带了。
     */
    private Integer isTop;
}
