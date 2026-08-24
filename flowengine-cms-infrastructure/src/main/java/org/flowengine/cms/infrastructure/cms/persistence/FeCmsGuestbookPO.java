package org.flowengine.cms.infrastructure.cms.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * CMS留言持久化对象
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("fe_cms_guestbook")
public class FeCmsGuestbookPO extends BaseEntity {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 站点ID */
    private Long siteId;

    /** 栏目ID */
    private Long categoryId;

    /** 类型 */
    private String type;

    /** 内容 */
    private String content;

    /** 姓名 */
    private String name;

    /** 邮箱 */
    private String email;

    /** 电话 */
    private String phone;

    /** 单位 */
    private String workunit;

    /** IP */
    private String ip;

    /** 回复人 */
    private String reUser;

    /** 回复时间 */
    private String reDate;

    /** 回复内容 */
    private String reContent;

    /** 删除标记: 0-正常 1-删除 2-待审核 */
    private String delFlag;
}