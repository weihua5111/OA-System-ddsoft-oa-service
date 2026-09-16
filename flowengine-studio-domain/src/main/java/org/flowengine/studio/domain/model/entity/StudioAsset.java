package org.flowengine.studio.domain.model.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * Studio 素材引用
 * <p>
 * 对应数据库表 studio_asset。文件本体由既有文件服务承载，本表只登记引用与元信息，
 * 避免把二进制内容灌进业务库。
 *
 * @author chenweihua
 */
@Data
@Accessors(chain = true)
@TableName("studio_asset")
public class StudioAsset implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键ID（雪花ID） */
    @TableId(type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 所属项目ID */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long projectId;

    /** 素材名称（原始文件名） */
    private String assetName;

    /** 素材类型：image / video / font / other */
    private String assetType;

    /** 文件访问地址 */
    private String fileUrl;

    /** 文件字节数 */
    private Long fileSize;

    /** MIME 类型 */
    private String mimeType;

    /** 图片宽度（非图片为 null） */
    private Integer width;

    /** 图片高度（非图片为 null） */
    private Integer height;

    /** 创建者 */
    private String createBy;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新者 */
    private String updateBy;

    /** 更新时间 */
    private LocalDateTime updateTime;

    /** 逻辑删除标志（0存在 1删除） */
    private String delFlag;
}
