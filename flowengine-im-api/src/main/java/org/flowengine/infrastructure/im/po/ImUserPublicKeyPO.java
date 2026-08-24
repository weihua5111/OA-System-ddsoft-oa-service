package org.flowengine.infrastructure.im.po;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@TableName("fe_im_user_public_key")
public class ImUserPublicKeyPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long userId;

    private String publicKey;

    private String keyType;

    private Integer status;

    private Boolean isActive;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;

    public void preInsert() {
        this.createTime = LocalDateTime.now();
        this.updateTime = LocalDateTime.now();
        if (this.status == null) {
            this.status = 0;
        }
        if (this.isActive == null) {
            this.isActive = false;
        }
    }
}
