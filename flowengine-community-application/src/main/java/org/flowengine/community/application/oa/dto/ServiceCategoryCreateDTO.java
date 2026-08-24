package org.flowengine.community.application.oa.dto;

/**
 * 服务分类创建/更新 DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
public class ServiceCategoryCreateDTO {

    /** 分类ID(更新时使用) */
    private String id;

    /** 分类名称 */
    private String name;

    /** 分类编码 */
    private String code;

    /** 父分类ID */
    private String parentId;

    /** 层级: 1-一级, 2-二级, 3-三级 */
    private Integer level;

    /** 排序 */
    private Integer sort;

    /** 分类图标 */
    private String icon;

    /** 分类颜色 */
    private String color;

    /** 状态: 0禁用, 1启用 */
    private Integer status;

    /** 是否叶子节点: 0否, 1是 */
    private Integer isLeaf;

    /** 备注 */
    private String memo;

    public ServiceCategoryCreateDTO() {
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getCode() {
        return code;
    }

    public void setCode(String code) {
        this.code = code;
    }

    public String getParentId() {
        return parentId;
    }

    public void setParentId(String parentId) {
        this.parentId = parentId;
    }

    public Integer getLevel() {
        return level;
    }

    public void setLevel(Integer level) {
        this.level = level;
    }

    public Integer getSort() {
        return sort;
    }

    public void setSort(Integer sort) {
        this.sort = sort;
    }

    public String getIcon() {
        return icon;
    }

    public void setIcon(String icon) {
        this.icon = icon;
    }

    public String getColor() {
        return color;
    }

    public void setColor(String color) {
        this.color = color;
    }

    public Integer getStatus() {
        return status;
    }

    public void setStatus(Integer status) {
        this.status = status;
    }

    public Integer getIsLeaf() {
        return isLeaf;
    }

    public void setIsLeaf(Integer isLeaf) {
        this.isLeaf = isLeaf;
    }

    public String getMemo() {
        return memo;
    }

    public void setMemo(String memo) {
        this.memo = memo;
    }
}
