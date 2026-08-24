package org.flowengine.workflow.web.vo;

import lombok.Data;

/**
 * 附件权限 VO
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
public class AttachmentPermissionVO {

    /**
     * 文件ID
     */
    private String fileId;

    /**
     * 是否可查看
     */
    private Boolean canView;

    /**
     * 是否可下载
     */
    private Boolean canDownload;

    /**
     * 是否可删除
     */
    private Boolean canDelete;

    /**
     * 是否可上传
     */
    private Boolean canUpload;

    /**
     * 是否为管理员
     */
    private Boolean isAdmin;
}
