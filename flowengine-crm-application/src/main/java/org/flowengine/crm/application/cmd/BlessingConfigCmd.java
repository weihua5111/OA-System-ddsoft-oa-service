package org.flowengine.crm.application.cmd;

import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;

/**
 * 自动祝福功能设置入参（BP-07）。
 *
 * <p>20261102-chenweihua：对应原型《生日自动祝福功能设置》《节假日自动祝福功能设置》
 * 的整张表单。
 *
 * <p><b>customerFilters 用 Object 承接</b>：前端按对象提交
 * （customerStatus / customerType / customerLevel / customerSource / customerScale / customerFocus
 * 六个键），写成 String 的话对象会在反序列化阶段直接报错；
 * 用 Map 也会把「前端提交了字符串形态的 JSON」这一种情况挡在门外。
 */
@Data
@Accessors(chain = true)
public class BlessingConfigCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键（保存时若已有则按档位更新，没有则新增） */
    private Long id;

    /** 配置类型：birthday 生日 / holiday 节假日 */
    private String configKind;

    /** 客户范围：all 全部客户 / specified 指定客户 */
    private String scopeType;

    /** 客户属性筛选条件（对象或 JSON 文本） */
    private Object customerFilters;

    /** 联系人口径：primary 首要联系人 / all 全部联系人 */
    private String contactMode;

    /** 是否发送手机短信祝福 */
    private Boolean smsEnabled;

    /** 短信内容 */
    private String smsContent;

    /** 是否发送邮件祝福 */
    private Boolean emailEnabled;

    /** 发件人邮箱 */
    private String senderEmail;

    /** 邮件标题 */
    private String emailTitle;

    /** 邮件正文 */
    private String emailContent;

    /** 发送时间（HH:mm） */
    private String sendTime;

    /** 自动祝福总开关 */
    private Boolean enabled;
}
