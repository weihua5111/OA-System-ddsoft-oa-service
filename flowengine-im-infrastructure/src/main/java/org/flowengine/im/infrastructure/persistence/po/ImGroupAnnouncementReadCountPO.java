package org.flowengine.im.infrastructure.persistence.po;

import lombok.Data;

/**
 * 群公告已读人数聚合结果（非表实体，仅用于 MyBatis 聚合查询映射）。
 *
 * @author 陈伟华
 * @date 2026-11-09
 */
@Data
public class ImGroupAnnouncementReadCountPO {

    /** 公告ID */
    private String announcementId;

    /** 该公告的已读人数 */
    private Long readCount;
}
