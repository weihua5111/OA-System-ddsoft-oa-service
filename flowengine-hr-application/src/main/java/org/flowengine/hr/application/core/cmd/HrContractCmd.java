package org.flowengine.hr.application.core.cmd;

import lombok.Data;
import org.flowengine.hr.domain.common.JsonBlockDeserializer;
import org.flowengine.hr.domain.common.JsonBlockSerializer;
import tools.jackson.databind.annotation.JsonDeserialize;

import java.io.Serial;
import java.io.Serializable;
import tools.jackson.databind.annotation.JsonSerialize;

/**
 * 合同新增/修改入参（前端 HrContract，core.ts）。
 * 20261117-chenweihua：日期 yyyy-MM-dd 字符串透传；attachments 是 JSON 整块 text（[{name,url}]）String 透传；
 * 单据审批字段（status/processInstanceId/approvedBy/approvedTime/approvalComment）由服务端维护，不接受入参；
 * userId 创建后不可迁移；revision 可缺省（B4-T4：冻结 DTO 无 revision，服务回退先读值，乐观锁语义不变）。
 */
@Data
public class HrContractCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键（修改必带） */
    private Long id;

    /** 员工 sys_user.user_id（创建必填，不可修改） */
    private Long userId;

    /** 合同类型：劳动合同 / 劳务合同 / 实习协议 / 保密协议 / 竞业限制 / 培训服务期 */
    private String type;

    /** 签署日期 yyyy-MM-dd */
    private String signDate;

    /** 合同起始日期 yyyy-MM-dd */
    private String startDate;

    /** 合同到期日期 yyyy-MM-dd（到期提醒依据） */
    private String endDate;

    /** 签订次数（第 N 次签订） */
    private Integer signTimes;

    /** 续签来源合同 id（首签为空） */
    private Long parentId;

    /** 合同状态：active / expiring / expired / terminated / renewed（缺省 active） */
    private String contractStatus;

    /** 附件 JSON 文本 [{name, url}]，整块透传 */
    @JsonSerialize(using = JsonBlockSerializer.class)
    @JsonDeserialize(using = JsonBlockDeserializer.class)
    private String attachments;

    /** 备注 */
    private String remark;

    /** 乐观锁版本号：可缺省（回退先读值），显式携带则校验 */
    private Integer revision;
}