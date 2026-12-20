package org.flowengine.asset.application.vo;

import lombok.Data;

/** 出参；ID 一律字符串，避免雪花 ID 在浏览器丢精度。 */
@Data
public class BillVO {

    private String id;
    private String billNo;
    private String billType;
    private String title;
    private String applicantId;
    private String applicantName;
    private String deptId;
    private String deptName;
    private String reason;
    private java.time.LocalDateTime applyTime;
    private String expectedDate;
    private String approveStatus;
    private java.time.LocalDateTime approveTime;
    private String approverId;
    private String effectStatus;
    private java.time.LocalDateTime effectTime;
    private String flowInstanceId;
    private java.math.BigDecimal amount;
    private String remark;
    private Integer revision;
    private java.util.List<BillItemVO> items;
}
