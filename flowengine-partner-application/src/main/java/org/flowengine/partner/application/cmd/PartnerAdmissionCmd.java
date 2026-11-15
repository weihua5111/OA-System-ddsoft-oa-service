package org.flowengine.partner.application.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 伙伴准入申请新增/修改入参（契约 01 卷资源 admission，附录 A.4）。
 * 20261115-chenweihua：字段以附录 A 为准；version 修改必带。
 * admissionNo 服务端生成不接受入参；reviewBy/reviewTime 由审核动作维护；
 * 修改时 partnerId 不可变更，status 是状态机（通用 update 不碰，流转走 review 动作）。
 */
@Data
public class PartnerAdmissionCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    /** 关联伙伴 id（可为空：邀请转正前的孤儿申请，仅超管可建） */
    private Long partnerId;

    /** 伙伴名称（冗余展示） */
    private String partnerName;

    /** 申请角色：partner_role_type 枚举 */
    private String roleType;

    /** 来源：manual / import / invite / portal（缺省 manual） */
    private String source;

    /** 新建时的初始状态：draft / submitted（缺省 draft；其余取值非法） */
    private String status;

    /** 提交日期 yyyy-MM-dd（submitted 时缺省取当天） */
    private String submitDate;

    /** 准入评分（自报分，0~100） */
    private BigDecimal score;

    /** 乐观锁版本号：修改必带 */
    private Integer version;
}