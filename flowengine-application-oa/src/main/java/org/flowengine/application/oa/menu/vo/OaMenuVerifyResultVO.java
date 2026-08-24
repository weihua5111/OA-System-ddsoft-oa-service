package org.flowengine.application.oa.menu.vo;

import java.time.LocalDateTime;

/**
 * 菜单验证结果VO
 *
 * @author ChenWeihua
 */
public record OaMenuVerifyResultVO(
        Boolean isAllow,
        Integer verifyType,
        String caseInfo,
        String verifyToken,
        Long expireTime
) {
}
