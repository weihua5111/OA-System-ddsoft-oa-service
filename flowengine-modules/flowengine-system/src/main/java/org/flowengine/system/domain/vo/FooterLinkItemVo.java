package org.flowengine.system.domain.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 页脚链接项 VO
 *
 */
@Data
public class FooterLinkItemVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 链接显示文字 */
    private String text;

    /** 跳转地址 */
    private String link;
}
