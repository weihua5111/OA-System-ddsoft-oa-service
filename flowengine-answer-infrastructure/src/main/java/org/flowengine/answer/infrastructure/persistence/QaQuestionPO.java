package org.flowengine.answer.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 20261126-chenweihua
 * 问答问题持久化对象（qa_question）——骨架，Task 4 按 V20261126_01 迁移补全字段。
 * 规范 §5.3：表映射注解只允许出现在 infrastructure 侧 PO，领域实体保持纯 POJO。
 *
 * <p>规范 §5.7：主键用雪花 ID（@TableId(type = IdType.ASSIGN_ID)）；
 * 条件查询全走 LambdaQueryWrapper，零 XML、零裸 SQL。
 */
@Data
@Accessors(chain = true)
@TableName("qa_question")
public class QaQuestionPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 逻辑删除标记（char(1)：0 存在 / 2 删除），Task 4 补全其余字段 */
    private String delFlag;
}