package org.flowengine.im.domain.vo;

import lombok.Data;

/**
 * IM会话创建VO
 *
 * @author 陈伟华
 */
@Data
public class IMSessionCreateVO {

    private Long userId;

    private Long targetId;

    private String targetName;

    private String targetAvatar;

    private String type;
}
