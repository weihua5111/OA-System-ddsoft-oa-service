package org.flowengine.crm.application.cmd;

import lombok.Data;

import java.io.Serializable;
import java.time.LocalDate;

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

    private Long customerId;

    private String customerName;

    private Boolean isKey;

    private Long ownerId;

    private String ownerName;

    private Long deptId;

    private String remark;
}
