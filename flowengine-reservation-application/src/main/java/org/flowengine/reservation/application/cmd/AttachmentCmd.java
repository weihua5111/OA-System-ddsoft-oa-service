package org.flowengine.reservation.application.cmd;

/**
 * 附件入参。
 * 20261007-chenweihua：只传 sys_oss 主键与展示用的元信息，不传二进制。
 * 文件上传走项目既有统一上传接口，预约域只登记引用——
 * 若在这里收文件，就等于又建了一条上传通道，附件清理与权限校验会出现两套逻辑。
 *
 * @param ossId    sys_oss 主键
 * @param fileName 文件名
 * @param fileUrl  访问地址
 * @param fileType 文件类型
 * @param fileSize 文件大小（字节）
 */
public record AttachmentCmd(Long ossId, String fileName, String fileUrl, String fileType, Long fileSize) {
}
