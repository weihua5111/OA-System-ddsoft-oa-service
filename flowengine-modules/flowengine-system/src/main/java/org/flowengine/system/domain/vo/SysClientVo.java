package org.flowengine.system.domain.vo;

import org.flowengine.system.domain.SysClient;
import cn.idev.excel.annotation.ExcelIgnoreUnannotated;
import cn.idev.excel.annotation.ExcelProperty;
import org.flowengine.common.excel.annotation.ExcelDictFormat;
import org.flowengine.common.excel.convert.ExcelDictConvert;
import io.github.linpeilie.annotations.AutoMapper;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;


/**
 * 授权管理视图对象 sys_client
 *
 * @author Michelle.Chung
 * @date 2023-05-15
 */
@Data
@ExcelIgnoreUnannotated
@AutoMapper(target = SysClient.class)
public class SysClientVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * id
     */
    @ExcelProperty(value = "id")
    private Long id;

    /**
     * 客户端id
     */
    @ExcelProperty(value = "客户端id")
    private String clientId;

    /**
     * 客户端key
     */
    @ExcelProperty(value = "客户端key")
    private String clientKey;

    /**
     * 客户端秘钥
     *
     * <p>20261019-安全审计整改项#37：此前这里带 {@code @ExcelProperty("客户端秘钥")}，
     * 于是 {@code SysClientController#export}（POST /system/client/export，权限点
     * {@code system:client:export}，非管理员专属）会把**全量客户端秘钥**导出成 xlsx。
     * 导出文件会落到下载目录、经邮件/IM 转发、留在共享盘上 —— 一旦生成，
     * 秘钥的生命周期就完全脱离系统的访问控制，轮转难度远高于库里的明文。</p>
     *
     * <p>这里只摘掉 Excel 注解、不动 JSON 序列化：类上有 {@code @ExcelIgnoreUnannotated}，
     * 没有 {@code @ExcelProperty} 的字段会被 EasyExcel 直接跳过 ⇒ 导出结果少一列「客户端秘钥」，
     * 不会有「空列」这种更迷惑的残留。JSON 侧暂未遮蔽，是因为编辑抽屉
     * （{@code client-operate-drawer.vue}）用列表行回填表单、且
     * {@code SysClientBo.clientSecret} 在 EditGroup 上 {@code @NotBlank}，
     * 单方面置空会导致管理员每次编辑都被迫重输密钥 —— 需与前端配合做掩码占位，
     * 已登记到待放行清单。</p>
     */
    private String clientSecret;

    /**
     * 授权类型
     */
    @ExcelProperty(value = "授权类型")
    private List<String> grantTypeList;

    /**
     * 授权类型
     */
    private String grantType;

    /**
     * 设备类型
     */
    private String deviceType;

    /**
     * token活跃超时时间
     */
    @ExcelProperty(value = "token活跃超时时间")
    private Long activeTimeout;

    /**
     * token固定超时时间
     */
    @ExcelProperty(value = "token固定超时时间")
    private Long timeout;

    /**
     * 状态（0正常 1停用）
     */
    @ExcelProperty(value = "状态", converter = ExcelDictConvert.class)
    @ExcelDictFormat(readConverterExp = "0=正常,1=停用")
    private String status;


}
