package org.flowengine.admin.application.market.dto;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 应用市场-应用安装DTO
 *
 * @author 陈伟华
 */
@Data
public class MarketAppInstallDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 应用ID */
    private Long appId;
}
