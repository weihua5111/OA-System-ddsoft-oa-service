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
import java.time.LocalDateTime;

/**
 * 浏览历史实体
 * <p>同一用户同一 URL 只保留一条，重复访问更新 visitTime 而非新增行。</p>
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("ec_browse_history")
public class EcBrowseHistory extends BaseEntity {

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

    /** 页面标题 */
    private String title;

    /** 页面地址 */
    private String url;

    /** 最近访问时间，分页主排序键 */
    private LocalDateTime visitTime;

    /** 删除标志：0-正常 1-已删除 */
    @TableLogic
    private Integer delFlag;
}
