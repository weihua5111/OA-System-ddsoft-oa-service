package org.flowengine.system.domain.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 页脚链接项 VO
 *
 * @author 陈伟华
 * @date 2026-08-12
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
