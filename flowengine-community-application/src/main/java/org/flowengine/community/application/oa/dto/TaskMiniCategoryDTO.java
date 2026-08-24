package org.flowengine.community.application.oa.dto;

/**
 * TaskMini 分类DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
public class TaskMiniCategoryDTO {

    /** 分类ID */
    private String id;

    /** 分类名称(事项类型) */
    private String matter;

    /** 分类数据(JSON) */
    private String data;

    /** 分类颜色 */
    private String color;

    /** 排序 */
    private Integer sort = 0;

    /** 用户ID */
    private String userId;

    public TaskMiniCategoryDTO() {
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getMatter() {
        return matter;
    }

    public void setMatter(String matter) {
        this.matter = matter;
    }

    public String getData() {
        return data;
    }

    public void setData(String data) {
        this.data = data;
    }

    public String getColor() {
        return color;
    }

    public void setColor(String color) {
        this.color = color;
    }

    public Integer getSort() {
        return sort;
    }

    public void setSort(Integer sort) {
        this.sort = sort;
    }

    public String getUserId() {
        return userId;
    }

    public void setUserId(String userId) {
        this.userId = userId;
    }
}
