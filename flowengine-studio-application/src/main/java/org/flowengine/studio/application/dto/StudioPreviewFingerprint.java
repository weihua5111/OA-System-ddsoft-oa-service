package org.flowengine.studio.application.dto;

import lombok.Data;

/**
 * 预览保鲜指纹（响应体几百字节）。
 * 20261028-chenweihua：预览页本地缓存（IndexedDB）的保鲜判定 ——
 * 前端拿 fingerprint 与自己缓存里存的值比对，一致则直接渲染本地 bundle，
 * 不一致才重新拉取完整 preview-bundle。
 *
 * <p>指纹构成 = 项目 revision + 内容长度 + 三张子表（页/画布/文件夹）的
 * 行集与各自 revision/update_time 聚合散列。任何一次编辑器保存（项目、页面、
 * 画布）、增删排序、软删回收都会改变它。</p>
 *
 * <p>字段全部输出为字符串：19 位雪花 ID 与 MD5 都不允许经过
 * JavaScript Number（精度丢失），项目里 write-numbers-as-strings 同样口径。</p>
 *
 * @author chenweihua
 */
@Data
public class StudioPreviewFingerprint {

    /** 项目主键（字符串，防前端精度丢失） */
    private String projectId;

    /** 项目 revision */
    private Long projectRevision;

    /** 组合指纹（服务端拼好的最终比对值，前端只认它） */
    private String fingerprint;
}
