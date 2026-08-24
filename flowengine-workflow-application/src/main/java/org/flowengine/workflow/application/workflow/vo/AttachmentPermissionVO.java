package org.flowengine.workflow.application.workflow.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 附件权限VO
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class AttachmentPermissionVO {

    private Long attachmentId;
    private boolean initiator;
    private boolean handler;
    private boolean ccUser;
    private boolean uploader;
    private boolean canView;
    private boolean canDelete;

    public static AttachmentPermissionVO none(Long attachmentId) {
        return new AttachmentPermissionVO(attachmentId, false, false, false, false, false, false);
    }
}
