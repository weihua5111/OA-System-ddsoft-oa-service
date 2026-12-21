package org.flowengine.asset.application.vo;

import lombok.Data;

/** DCIM 访客预约 出参；ID 与日期统一转字符串，避免精度丢失。 */
@Data
public class DcimVisitorBookingVO {
    private String id;
    private String delFlag;
    private Integer revision;
    private String visitorNo;
    private String name;
    private String company;
    private String visitTime;
    private String escort;
    private String approvalStatus;
    private String accessStatus;
}
