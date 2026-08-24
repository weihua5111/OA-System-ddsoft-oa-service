package org.flowengine.community.infrastructure.persistence.po;

import lombok.Data;

/**
 * 微博用户关注 PO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
public class WeiboUsersFollowPO {

    private String id;
    private String personId;
    private String followedId;
    private String offid;
    private Integer isAgreed;
    private String followType;
}
