package org.flowengine.crm.application.cmd;

import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 销售线索新增/修改入参。
 * 20261026-chenweihua：convertedCustomerId/convertTime/followupCount/lastFollowupTime 是系统维护的
 * 转换与聚合痕迹，允许客户端写入等于允许伪造「已转客户」的事实，故应用层会覆盖它们。
 */
@Data
public class LeadCmd implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long id;

    private String leadNo;

    private String leadName;

    private String customerName;

    private String source;

    private String status;

    private Integer level;

    private String contactName;

    private String contactPhone;

    private String contactEmail;

    /**
     * 20261102-chenweihua（BP-12）：联系人属性七件套。
     *
     * <p>原型《线索详情》《添加线索》都要这七项，此前线索表没有这几列。
     */
    private String honorific;

    private String role;

    private String position;

    private String tel;

    private String fax;

    private String wechat;

    private String qq;

    private String industry;

    private String city;

    private Long ownerId;

    private String ownerName;

    private Long deptId;

    private Boolean isPublic;

    /** 系统维护：转客户后回填的目标客户主键，客户端入参被忽略 */
    private Long convertedCustomerId;

    /** 系统维护：转客户时间，客户端入参被忽略 */
    private LocalDateTime convertTime;

    /** 系统维护：跟进次数，客户端入参被忽略 */
    private Integer followupCount;

    /** 系统维护：最后跟进时间，客户端入参被忽略 */
    private LocalDateTime lastFollowupTime;

    private LocalDateTime nextFollowupTime;

    private String remark;
}
