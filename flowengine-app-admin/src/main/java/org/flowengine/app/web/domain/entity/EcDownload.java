package org.flowengine.app.web.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.flowengine.common.mybatis.core.domain.BaseEntity;

import java.io.Serial;

/**
 * 下载记录实体
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("ec_download")
public class EcDownload extends BaseEntity {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键，数据库序列自增 */
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    // ec_ 表按手册 DDL 建表：无 create_dept 列、create_by 为 varchar，
    // BaseEntity 的 Long 型审计字段与之不符，参照 NewtabPageSettings 先例屏蔽
    @TableField(exist = false)
    private Long createDept;

    @TableField(exist = false)
    private Long createBy;

    @TableField(exist = false)
    private Long updateBy;

    /** 所属用户 */
    private Long userId;

    /** 文件名 */
    private String name;

    /** 下载地址 */
    private String url;

    /** 状态：downloading/completed/failed */
    private String status;

    /** 进度百分比 0-100 */
    private Integer progress;

    /** 删除标志：0-正常 1-已删除 */
    @TableLogic
    private Integer delFlag;
}
