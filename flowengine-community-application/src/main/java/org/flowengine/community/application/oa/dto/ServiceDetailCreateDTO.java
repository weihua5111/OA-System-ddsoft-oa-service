package org.flowengine.community.application.oa.dto;

/**
 * 服务详情创建/更新 DTO
 *
 * @author 陈伟华
 * @since JDK 25
 */
public class ServiceDetailCreateDTO {

    /** 详情ID(更新时使用) */
    private String id;

    /** 服务ID */
    private String serviceId;

    /** 详情类型: feature-功能介绍, usage-使用说明, faq-常见问题, changelog-更新日志 */
    private String detailType;

    /** 标题 */
    private String title;

    /** 内容(Markdown) */
    private String content;

    /** 排序 */
    private Integer sort;

    /** 状态: 0禁用, 1启用 */
    private Integer status;

    /** 备注 */
    private String remark;

    public ServiceDetailCreateDTO() {
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getServiceId() {
        return serviceId;
    }

    public void setServiceId(String serviceId) {
        this.serviceId = serviceId;
    }

    public String getDetailType() {
        return detailType;
    }

    public void setDetailType(String detailType) {
        this.detailType = detailType;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getContent() {
        return content;
    }

    public void setContent(String content) {
        this.content = content;
    }

    public Integer getSort() {
        return sort;
    }

    public void setSort(Integer sort) {
        this.sort = sort;
    }

    public Integer getStatus() {
        return status;
    }

    public void setStatus(Integer status) {
        this.status = status;
    }

    public String getRemark() {
        return remark;
    }

    public void setRemark(String remark) {
        this.remark = remark;
    }
}
