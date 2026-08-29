package org.flowengine.cms.domain.model.cms.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.flowengine.common.mybatis.core.domain.BaseEntity;

/**
 * 留言实体
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class CmsGuestbook extends BaseEntity {

    private static final long serialVersionUID = 1L;

    public CmsGuestbook() {
    }

    public CmsGuestbook(Long id) {
        this.setId(id);
    }

    /** 主键ID */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 站点ID */
    private Long siteId;

    /** 栏目ID */
    private Long categoryId;

    /** 留言类型 */
    private String type;

    /** 留言内容 */
    private String content;

    /** 姓名 */
    private String name;

    /** 邮箱 */
    private String email;

    /** 电话 */
    private String phone;

    /** 单位 */
    private String workunit;

    /** 留言IP */
    private String ip;

    /** 回复人 */
    private String reUser;

    /** 回复时间 */
    private String reDate;

    /** 回复内容 */
    private String reContent;

    /** 删除标记: 0-正常 1-删除 2-待审核 */
    @TableLogic
    private String delFlag;

    /** 咨询类型 */
    public static final String TYPE_CONSULT = "consult";

    /** 建议类型 */
    public static final String TYPE_SUGGEST = "suggest";

    /** 投诉类型 */
    public static final String TYPE_COMPLAINT = "complaint";

    /** 其它类型 */
    public static final String TYPE_OTHER = "other";

    /**
     * 是否已回复
     */
    public boolean isReplied() {
        return reContent != null && !reContent.isBlank();
    }
}