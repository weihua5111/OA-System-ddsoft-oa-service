package org.flowengine.answer.application.dto;

import lombok.Data;

/**
 * 附件 VO（前后端契约，设计书 §5.3）。
 * 20261126-chenweihua：id 一律 String（write-numbers-as-strings 口径）；
 * 落库形态为 qa_question.attachments text 列的 JSON 数组字符串，由应用层序列化/解析。
 */
@Data
public class AttachmentVO {

    /** 附件 ID（前端上传组件生成或文件服务返回，String 承载） */
    private String id;

    /** 原始文件名 */
    private String fileName;

    /** 下载/预览地址 */
    private String fileHref;
}
