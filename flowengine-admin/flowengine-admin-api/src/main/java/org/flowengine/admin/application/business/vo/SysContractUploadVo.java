package org.flowengine.admin.application.business.vo;

import lombok.AllArgsConstructor;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 合同附件上传结果
 *
 * <p>20261104-chenweihua 说明：字段名固定为 name/url/relativeUrl，与前端
 * {@code uploadContractFile} 的返回类型一致。上传阶段只把文件写到磁盘、不写库，
 * 附件记录随合同表单整体保存才入库，这样用户「上传后又不保存」不会留下孤儿数据。</p>
 */
@Data
@AllArgsConstructor
public class SysContractUploadVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 原始文件名，前端列表展示用 */
    private String name;

    /** 浏览器可直接访问的地址 */
    private String url;

    /** 相对存储根目录的路径，删除磁盘文件时用 */
    private String relativeUrl;
}
