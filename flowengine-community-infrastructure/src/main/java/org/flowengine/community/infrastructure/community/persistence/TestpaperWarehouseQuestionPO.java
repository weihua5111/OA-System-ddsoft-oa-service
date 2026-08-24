package org.flowengine.community.infrastructure.community.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serial;
import java.time.LocalDateTime;

/**
 * 题库题目表实体
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("testpaper_warehouse_question")
public class TestpaperWarehouseQuestionPO extends CommunityBasePO {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 题库ID
     */
    private String warehouseId;

    /**
     * 题目名称
     */
    private String questionName;

    /**
     * 题目类型：1单选 2多选 3判断 4问答
     */
    private Integer questionType;

    /**
     * 正确答案
     */
    private String rightAnswer;

    /**
     * 选项内容(JSON数组格式)
     */
    private String optionContent;

    /**
     * 题目分值
     */
    private Integer score;

    /**
     * 排序
     */
    private Integer sort;
}
