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
 * 录音记录实体
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("ec_audio_record")
public class EcAudioRecord extends BaseEntity {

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

    /** 录音文件名（含扩展名） */
    private String name;

    /** 对象存储 URL 或本机绝对路径 */
    private String path;

    /** 时长（秒） */
    private Integer duration;

    /** 文件大小（字节） */
    private Long size;

    /** 存储类型：local/oss */
    private String storageType;

    /** 删除标志：0-正常 1-已删除 */
    @TableLogic
    private Integer delFlag;
}
