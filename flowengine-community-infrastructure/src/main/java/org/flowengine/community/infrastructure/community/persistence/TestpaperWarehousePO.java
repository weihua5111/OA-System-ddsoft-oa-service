package org.flowengine.community.infrastructure.community.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serial;
import java.time.LocalDateTime;

/**
 * 题库主表实体
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("testpaper_warehouse")
public class TestpaperWarehousePO extends CommunityBasePO {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 题库名称
     */
    private String name;

    /**
     * 题库描述
     */
    private String description;

    /**
     * 是否所有人可管理：0否 1是
     */
    private Integer authAllUser;

    /**
     * 指定可管理用户ID列表，JSON格式
     */
    private String authUserIds;

    /**
     * 题目数量
     */
    private Integer questionCount;

    /**
     * 单选题数量
     */
    private Integer singleChoice;

    /**
     * 多选题数量
     */
    private Integer multipleChoice;
}
