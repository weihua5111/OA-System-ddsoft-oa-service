package org.flowengine.partner.application.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 伙伴黑名单列入/修改入参（契约 01 卷资源 blacklist，附录 A.5）。
 * 20261115-chenweihua：POST 即「列入」动作（契约 §1.3），reason 必填、type 必须 black/gray、
 * 同一伙伴已有生效记录时报「伙伴「{name}」已在黑名单中」。
 * status 由服务端维护（列入置 active，解禁走 release 动作），不接受客户端入参；
 * releaseReason/releaseBy 由解禁动作维护；version 修改必带。
 */
@Data
public class PartnerBlacklistCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    /** 所属伙伴 id（新建必带） */
    private Long partnerId;

    /** 伙伴名称（缺省取父伙伴名称） */
    private String partnerName;

    /** blacklist_type 枚举：black / gray（缺省 black） */
    private String type;

    /** 列入原因（必填） */
    private String reason;

    /** 生效日期 yyyy-MM-dd（缺省当天） */
    private String effectiveDate;

    /** 生效范围：group 集团 / company 本公司 */
    private String scope;

    /** 乐观锁版本号：修改必带 */
    private Integer version;
}