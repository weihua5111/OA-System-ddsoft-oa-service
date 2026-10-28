package org.flowengine.crm.application.cmd;

import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 客户关怀命令对象。
 * 20261026-chenweihua：只承载业务列，审计列由服务端维护，前端提交一律忽略。
 *
 * <p><b>status 与处理三列不接受前端传值</b>：状态只能经「处理」动作流转，
 * 处理时间、处理人、处理结果也只由那个动作写入 ——
 * 前端能直接改「已处理」，就等于处理过没处理过在账上分不出来。
 */
@Data
public class CustomerCareCmd {

    /** 主键，修改时必填 */
    private Long id;

    /** 客户 id */
    private Long customerId;

    /** 客户名称 */
    private String customerName;

    /** 联系人 id */
    private Long contactId;

    /** 联系人姓名 */
    private String contactName;

    /** 生日 */
    private LocalDate birthday;

    /** 关怀类型：birthday 生日 / holiday 节假日 */
    private String careType;

    /** 处理状态（服务端忽略前端传值，只能经处理动作流转） */
    private String status;

    /** 处理时间（服务端忽略前端传值，只能经处理动作写入） */
    private LocalDateTime handleTime;

    /** 处理人 id（服务端忽略前端传值，只能经处理动作写入） */
    private Long handleUserId;

    /** 处理人姓名（服务端忽略前端传值，只能经处理动作写入） */
    private String handleUserName;

    /** 祝福语内容 */
    private String wishContent;

    /** 发送渠道 */
    private String sendChannel;

    /** 备注 */
    private String remark;
}
