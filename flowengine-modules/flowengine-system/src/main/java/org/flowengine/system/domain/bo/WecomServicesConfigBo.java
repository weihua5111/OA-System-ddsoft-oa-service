package org.flowengine.system.domain.bo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * 企业微信服务页配置入参。
 *
 * <p>校验刻意写在应用层而不是注解上：本模块既有 BO 的 jakarta validation 由
 * Controller 的 @Validated 触发，但保存接口的字段可全为空（表示清空配置），
 * 用 @NotBlank 会把「清空」误判为非法请求。</p>
 */
@Data
public class WecomServicesConfigBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private String carouselId;

    private String infoColumnId;

    private String helpColumnId;

    private String serviceImage;

    private String serviceHtml;

    private List<String> appIds;
}
