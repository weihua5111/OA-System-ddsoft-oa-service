package org.flowengine.crm.application.cmd;

import lombok.Data;

import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 联系人新增/修改入参。
 * 20261026-chenweihua：customerName 是冗余列，允许客户端传但应用层会以客户主数据为准回填，
 * 否则改名客户后联系人列表上会留着旧客户名。
 */
@Data
public class ContactCmd implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long id;

    private String contactNo;

    private String contactName;

    private String gender;

    private LocalDate birthday;

    private String position;

    private String role;

    private String phone;

    private String wechat;

    private String email;

    /**
     * 20261102-chenweihua（BP-12）：固定电话 / 传真 / QQ / 所在地区 / 详细地址 / 下次跟进。
     *
     * <p>「尊称」不在这儿 —— 它落在 gender 列上（先生→male / 女士→female），
     * 另立一列会出现两个真值来源。
     */
    private String tel;

    private String fax;

    private String qq;

    private String region;

    private String address;

    private LocalDateTime nextFollowupTime;

    private Long customerId;

    private String customerName;

    private Boolean isKey;

    private Long ownerId;

    private String ownerName;

    private Long deptId;

    private String remark;
}
