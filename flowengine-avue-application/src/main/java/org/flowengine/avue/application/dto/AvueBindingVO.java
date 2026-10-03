package org.flowengine.avue.application.dto;

import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * 20261003-chenweihua：绑定配置的读写视图
 * <p>
 * 与 FeAvueBinding 实体一一对应，instanceColumns 在 VO 层是 List，落库时序列化为 JSON 文本，
 * 避免前端自己拼 JSON 字符串。
 */
@Data
@Accessors(chain = true)
public class AvueBindingVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private String configId;

    /** none / form / flow_step */
    private String bindType;

    private String formId;

    private String formKey;

    private Integer formVersion;

    private String flowId;

    private String stepKey;

    /** crud / freeflow / process */
    private String addBehavior;

    private String procKey;

    private List<String> instanceColumns;

    /** self / dept / all */
    private String rowScope;
}
