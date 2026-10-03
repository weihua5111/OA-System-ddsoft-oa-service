package org.flowengine.avue.application.support;

import lombok.Data;
import lombok.experimental.Accessors;

import java.util.Map;

/**
 * 20261003-chenweihua：新建提交上下文（传给行为钩子）
 * <p>
 * 数据执行器只负责"把业务行写进物理表"，自由流与流程发起由各自的钩子接走。
 * 这样 avue 模块既不需要依赖 workflow（流程发起在 Flowable 域），
 * 也不会在自由流尚未就绪时编译不过。
 */
@Data
@Accessors(chain = true)
public class AvueSubmitContext {

    private String configId;

    /** 物理表主键（行标识） */
    private String rowId;

    /** 业务行唯一键，发起流程时作为 businessKey */
    private String instId;

    private String formKey;

    private Integer formVersion;

    private String tableName;

    private String procKey;

    /** 表单字段值（prop → value） */
    private Map<String, Object> data;

    /** 自由流：收件人 */
    private java.util.List<String> targetUsers;

    /** 自由流：抄送人 */
    private java.util.List<String> ccUsers;

    private String title;
}
