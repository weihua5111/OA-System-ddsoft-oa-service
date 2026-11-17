package org.flowengine.partner.application.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * POS 文件解析入参（契约 04 卷 §4.4 POST /partner/posImport/import）。
 * 20261116-chenweihua：content 为 CSV 文本内容（实现定义入参，§4.9 注明）；
 * 表头 sku,date,qty,amount，逐行校验，错误行按物理行号返回。
 */
@Data
public class PartnerPosImportParseCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** CSV 文件文本内容（必填） */
    private String content;
}